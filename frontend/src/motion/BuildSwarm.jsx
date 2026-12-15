import { useEffect, useMemo, useRef, useState } from 'react'
import Icon from '../components/Icon.jsx'
import { prefersReducedMotion } from '../ui.js'

/**
 * The agentic build view. Your sources sit on the left, your sign on the right, and a swarm of small
 * agents runs between them: they pick up from whichever sources the current build step reads, carry it
 * across, and paint it into the sign, whose letters light up as the steps finish. Beneath it a log prints
 * each real step as it starts and ends. Nothing in the log is invented; it is the build's own steps.
 *
 * The swarm is a canvas drawn only while the build runs and the panel is on screen. Reduced motion: the
 * canvas is left out, and the nodes, sign and log still show progress.
 */

// Which sources each backend step works from. Unknown steps use every source.
const STEP_SOURCES = {
  read: ['note', 'link', 'menu', 'photo'],
  research: ['web'],
  extract: ['note', 'link', 'web'],
  menu: ['menu'],
  write: ['note', 'web'],
}

const NODE_META = {
  note: { icon: 'note', label: 'Notes' },
  link: { icon: 'link', label: 'Links' },
  menu: { icon: 'menu', label: 'Menu' },
  photo: { icon: 'image', label: 'Photos' },
  web: { icon: 'globe', label: 'The web' },
}

const AGENTS = 34

function clock(ms) {
  const s = Math.max(0, Math.round(ms / 1000))
  return `${String(Math.floor(s / 60)).padStart(2, '0')}:${String(s % 60).padStart(2, '0')}`
}

export default function BuildSwarm({ site, build }) {
  const boxRef = useRef(null)
  const canvasRef = useRef(null)
  const signRef = useRef(null)
  const nodeRefs = useRef({})
  const steps = build.steps || []
  const current = steps.find((s) => s.state === 'running')
  const done = steps.filter((s) => s.state === 'done' || s.state === 'skipped').length
  const pct = done / Math.max(steps.length, 1)

  const counts = useMemo(() => {
    const c = (p) => site.sources.filter(p).length
    return {
      note: c((s) => s.type === 'note'),
      link: c((s) => s.type === 'link'),
      menu: c((s) => s.role === 'menu'),
      photo: c((s) => s.role === 'gallery' || s.role === 'team'),
      web: null,
    }
  }, [site.sources])

  const hot = useMemo(() => new Set(current ? STEP_SOURCES[current.key] || Object.keys(NODE_META) : []), [current])
  const hotRef = useRef(hot)
  hotRef.current = hot

  // The log: one line per step start and finish, timed from the build's start.
  const [log, setLog] = useState([])
  const seen = useRef({})
  useEffect(() => {
    const t0 = build.startedAt ? new Date(build.startedAt).getTime() : Date.now()
    const add = []
    steps.forEach((s, i) => {
      const prev = seen.current[s.key]
      if (prev === s.state) return
      seen.current[s.key] = s.state
      if (s.state === 'running') add.push({ id: `${s.key}-run`, n: i + 1, text: s.label, detail: s.detail, word: 'Started', at: Date.now() - t0 })
      if (s.state === 'done') add.push({ id: `${s.key}-done`, n: i + 1, text: s.label, detail: s.detail, word: 'Done', at: Date.now() - t0 })
    })
    if (add.length) setLog((l) => [...l, ...add].slice(-7))
  }, [steps, build.startedAt])

  // The swarm itself.
  useEffect(() => {
    const box = boxRef.current
    const canvas = canvasRef.current
    if (!box || !canvas || prefersReducedMotion()) return undefined
    const ctx = canvas.getContext('2d')
    const dpr = Math.min(window.devicePixelRatio || 1, 1.5)
    let W = 0
    let H = 0
    let nodes = {}
    let target = { x: 0, y: 0, w: 0, h: 0 }
    let raf = 0
    let visible = true
    let last = 0

    const measure = () => {
      const r = box.getBoundingClientRect()
      W = r.width
      H = r.height
      canvas.width = Math.round(W * dpr)
      canvas.height = Math.round(H * dpr)
      canvas.style.width = `${W}px`
      canvas.style.height = `${H}px`
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
      nodes = {}
      for (const [k, el] of Object.entries(nodeRefs.current)) {
        if (!el) continue
        const n = el.getBoundingClientRect()
        nodes[k] = { x: n.right - r.left - 6, y: n.top - r.top + n.height / 2 }
      }
      const s = signRef.current?.getBoundingClientRect()
      if (s) target = { x: s.left - r.left, y: s.top - r.top, w: s.width, h: s.height }
    }

    const COLORS = ['#E7B551', '#7AACF6', '#F4F0E7']
    const agents = Array.from({ length: AGENTS }, (_, i) => ({
      t: Math.random(),
      speed: 0.35 + Math.random() * 0.5,
      from: null,
      tx: 0,
      ty: 0,
      bend: (Math.random() - 0.5) * 1.4,
      c: COLORS[i % 3],
      trail: [],
      back: Math.random() < 0.5,
    }))

    const pickSource = () => {
      const keys = [...hotRef.current].filter((k) => nodes[k])
      const pool = keys.length ? keys : Object.keys(nodes)
      return pool[Math.floor(Math.random() * pool.length)]
    }
    const retarget = (a) => {
      a.from = pickSource()
      a.tx = target.x + target.w * (0.12 + Math.random() * 0.76)
      a.ty = target.y + target.h * (0.2 + Math.random() * 0.6)
      a.bend = (Math.random() - 0.5) * 1.4
      a.speed = 0.35 + Math.random() * 0.5
    }

    const pos = (a, t) => {
      const n = nodes[a.from] || { x: 0, y: H / 2 }
      const mx = (n.x + a.tx) / 2
      const my = (n.y + a.ty) / 2 + a.bend * 90
      const u = 1 - t
      return { x: u * u * n.x + 2 * u * t * mx + t * t * a.tx, y: u * u * n.y + 2 * u * t * my + t * t * a.ty }
    }

    const draw = (dt) => {
      ctx.clearRect(0, 0, W, H)
      const live = hotRef.current.size > 0
      // Faint wires from every hot source to the sign.
      for (const [k, n] of Object.entries(nodes)) {
        const on = hotRef.current.has(k)
        ctx.strokeStyle = on ? 'rgba(231, 181, 81, 0.35)' : 'rgba(244, 240, 231, 0.08)'
        ctx.lineWidth = 1
        ctx.setLineDash([3, 6])
        ctx.beginPath()
        ctx.moveTo(n.x, n.y)
        ctx.quadraticCurveTo((n.x + target.x) / 2, n.y, target.x, target.y + target.h / 2)
        ctx.stroke()
      }
      ctx.setLineDash([])
      for (const a of agents) {
        if (!a.from || !nodes[a.from]) retarget(a)
        a.t += dt * a.speed * (live ? 1 : 0.25) * (a.back ? -1 : 1)
        if (a.t >= 1) { a.back = true; a.t = 1 }
        if (a.t <= 0) { a.back = false; a.t = 0; retarget(a) }
        const p = pos(a, a.t)
        a.trail.push(p)
        if (a.trail.length > 10) a.trail.shift()
        for (let i = 1; i < a.trail.length; i++) {
          ctx.strokeStyle = a.c
          ctx.globalAlpha = (i / a.trail.length) * (a.back ? 0.18 : 0.55)
          ctx.lineWidth = 2
          ctx.beginPath()
          ctx.moveTo(a.trail[i - 1].x, a.trail[i - 1].y)
          ctx.lineTo(a.trail[i].x, a.trail[i].y)
          ctx.stroke()
        }
        ctx.globalAlpha = a.back ? 0.5 : 1
        ctx.fillStyle = a.c
        // Outbound agents carry a block of material; returning ones are empty dots.
        if (a.back) {
          ctx.beginPath()
          ctx.arc(p.x, p.y, 1.6, 0, Math.PI * 2)
          ctx.fill()
        } else {
          ctx.fillRect(p.x - 3, p.y - 3, 6, 6)
        }
        // A spark where an agent lands on the sign.
        if (!a.back && a.t > 0.97) {
          ctx.globalAlpha = 0.6
          ctx.beginPath()
          ctx.arc(a.tx, a.ty, 7, 0, Math.PI * 2)
          ctx.strokeStyle = '#E7B551'
          ctx.stroke()
        }
        ctx.globalAlpha = 1
      }
    }

    let frames = 0
    const loop = (now) => {
      raf = 0
      // Layout can shift under the panel (fonts, the step transition), so re-measure now and then.
      if (frames++ % 45 === 0) measure()
      const dt = last ? Math.min(0.05, (now - last) / 1000) : 1 / 60
      last = now
      draw(dt)
      if (visible && document.visibilityState === 'visible') raf = requestAnimationFrame(loop)
      else last = 0
    }
    const start = () => { if (!raf) raf = requestAnimationFrame(loop) }

    measure()
    const ro = new ResizeObserver(measure)
    ro.observe(box)
    document.fonts?.ready.then(measure)
    const io = new IntersectionObserver(([e]) => { visible = e.isIntersecting; if (visible) start() })
    io.observe(box)
    const vis = () => start()
    document.addEventListener('visibilitychange', vis)
    start()
    return () => {
      cancelAnimationFrame(raf)
      ro.disconnect()
      io.disconnect()
      document.removeEventListener('visibilitychange', vis)
    }
  }, [])

  const letters = [...site.businessName]
  const lit = Math.round(letters.length * Math.max(pct, current ? 0.08 : 0))

  return (
    <section className="sb-swarm" role="status" aria-label="Build in progress">
      <div className="sb-swarm-stage" ref={boxRef}>
        <canvas ref={canvasRef} className="sb-swarm-canvas" aria-hidden="true" />
        <ul className="sb-swarm-nodes" aria-label="Sources being read">
          {Object.entries(NODE_META).map(([k, m]) => (
            <li key={k} ref={(el) => { nodeRefs.current[k] = el }} className={hot.has(k) ? 'is-hot' : ''}>
              <Icon name={m.icon} size={16} />
              <span>{m.label}</span>
              {counts[k] !== null && <span className="n">{counts[k]}</span>}
            </li>
          ))}
        </ul>
        <div className="sb-swarm-sign" ref={signRef}>
          <span className="sb-screw tl" aria-hidden="true" />
          <span className="sb-screw tr" aria-hidden="true" />
          <span className="sb-screw bl" aria-hidden="true" />
          <span className="sb-screw br" aria-hidden="true" />
          <div className="sb-swarm-name">
            <span className="visually-hidden">{site.businessName}</span>
            {letters.map((ch, i) => (
              <span key={i} className={i < lit ? 'is-lit' : ''} style={{ '--i': i }} aria-hidden="true">{ch}</span>
            ))}
          </div>
          <div className="sb-swarm-city">{site.city}</div>
          <div className="sb-swarm-pct"><span style={{ transform: `scaleX(${pct})` }} /></div>
        </div>
      </div>
      <div className="sb-swarm-now">
        <h2 className="sb-display-m">{current ? current.label : 'Getting started'}</h2>
        <p className="sb-standfirst">{current?.detail || 'This page updates by itself. You can leave it open.'}</p>
      </div>
      <ol className="sb-swarm-log" aria-label="Build log">
        {log.map((l) => (
          <li key={l.id} className={l.word === 'Done' ? 'is-done' : ''}>
            <span className="t sb-mono">{clock(l.at)}</span>
            <span className="w">{l.word}</span>
            <span className="x">{l.text}{l.detail ? <span className="sb-muted">. {l.detail}</span> : null}</span>
          </li>
        ))}
      </ol>
    </section>
  )
}
