import { useEffect, useRef } from 'react'
import { prefersReducedMotion } from '../ui.js'

/**
 * Liquid cursor reveal. A canvas over `hostRef` shows a second, painted version of the host wherever the
 * pointer has just been: the trail is a chain of circles merged by an SVG "goo" filter, so it moves like
 * wet paint and closes up behind the pointer.
 *
 * `paint(ctx, width, height, hostEl)` draws the hidden layer in CSS pixels. It is redrawn when the host
 * resizes and after fonts load, never per frame. The loop only runs while paint is drying, so an idle
 * hero costs nothing. Reduced motion: no canvas at all.
 */
export default function LiquidReveal({ hostRef, paint, radius = 78, intro = true }) {
  const canvasRef = useRef(null)
  const paintRef = useRef(paint)
  paintRef.current = paint

  useEffect(() => {
    const host = hostRef.current
    const canvas = canvasRef.current
    if (!host || !canvas || prefersReducedMotion()) return undefined

    const dpr = Math.min(window.devicePixelRatio || 1, 1.5)
    const ctx = canvas.getContext('2d')
    const mask = document.createElement('canvas')
    const mctx = mask.getContext('2d')
    const layer = document.createElement('canvas')
    const lctx = layer.getContext('2d')
    // Canvas filters that reference SVG are Chromium and Firefox only; elsewhere the trail is soft-edged.
    const goo = typeof ctx.filter === 'string' && !/^((?!chrome|android|firefox).)*safari/i.test(navigator.userAgent)

    let w = 0
    let h = 0
    let raf = 0
    let alive = false
    const points = []

    const rebuild = () => {
      const r = host.getBoundingClientRect()
      w = Math.round(r.width)
      h = Math.round(r.height)
      for (const c of [canvas, mask, layer]) {
        c.width = Math.round(w * dpr)
        c.height = Math.round(h * dpr)
      }
      canvas.style.width = `${w}px`
      canvas.style.height = `${h}px`
      lctx.setTransform(dpr, 0, 0, dpr, 0, 0)
      lctx.clearRect(0, 0, w, h)
      paintRef.current(lctx, w, h, host)
      mctx.setTransform(dpr, 0, 0, dpr, 0, 0)
    }

    const add = (x, y, speed) => {
      const last = points[points.length - 1]
      // Fill gaps after a fast move so the trail stays one continuous stroke.
      if (last) {
        const d = Math.hypot(x - last.x, y - last.y)
        const steps = Math.min(8, Math.floor(d / 18))
        for (let i = 1; i <= steps; i++) {
          const t = i / (steps + 1)
          points.push({ x: last.x + (x - last.x) * t, y: last.y + (y - last.y) * t, born: performance.now(), size: last.size })
        }
      }
      const size = radius * (0.7 + Math.min(speed, 40) / 60)
      points.push({ x, y, born: performance.now(), size })
      if (points.length > 140) points.splice(0, points.length - 140)
      wake()
    }

    const LIFE = 1100
    const frame = (now) => {
      raf = 0
      mctx.clearRect(0, 0, w, h)
      mctx.fillStyle = '#fff'
      let live = 0
      for (const p of points) {
        const age = (now - p.born) / LIFE
        if (age >= 1) continue
        live++
        // Ease out: paint spreads quickly, then shrinks back as it dries.
        const k = age < 0.12 ? age / 0.12 : 1 - (age - 0.12) / 0.88
        const r = p.size * Math.max(0, k) ** 0.8
        if (r < 1) continue
        mctx.beginPath()
        mctx.arc(p.x, p.y, r, 0, Math.PI * 2)
        mctx.fill()
      }
      while (points.length && now - points[0].born > LIFE) points.shift()

      ctx.setTransform(1, 0, 0, 1, 0, 0)
      ctx.globalCompositeOperation = 'source-over'
      ctx.clearRect(0, 0, canvas.width, canvas.height)
      ctx.filter = goo ? 'url(#sb-goo)' : 'blur(6px)'
      ctx.drawImage(mask, 0, 0)
      ctx.filter = 'none'
      ctx.globalCompositeOperation = 'source-in'
      ctx.drawImage(layer, 0, 0)
      ctx.globalCompositeOperation = 'source-over'

      alive = live > 0
      if (alive) raf = requestAnimationFrame(frame)
    }
    function wake() { if (!raf) raf = requestAnimationFrame(frame) }

    let lx = null
    let ly = null
    const move = (e) => {
      const r = host.getBoundingClientRect()
      const x = e.clientX - r.left
      const y = e.clientY - r.top
      const speed = lx === null ? 0 : Math.hypot(x - lx, y - ly)
      lx = x
      ly = y
      add(x, y, speed)
    }
    const leave = () => { lx = null; ly = null }

    // A first stroke across the headline, so people see that the hero can be painted.
    let introTimer = 0
    let introRaf = 0
    const playIntro = () => {
      const head = host.querySelector('.sb-hero-head')
      if (!head) return
      const hr = head.getBoundingClientRect()
      const r = host.getBoundingClientRect()
      const x0 = hr.left - r.left - 20
      const x1 = hr.left - r.left + hr.width * 0.95
      const y0 = hr.top - r.top + hr.height * 0.25
      const y1 = hr.top - r.top + hr.height * 0.8
      const start = performance.now()
      const step = (now) => {
        const t = Math.min(1, (now - start) / 1300)
        const e = t < 0.5 ? 2 * t * t : 1 - (-2 * t + 2) ** 2 / 2
        add(x0 + (x1 - x0) * e, y0 + (y1 - y0) * e + Math.sin(e * Math.PI * 3) * 26, 24)
        if (t < 1) introRaf = requestAnimationFrame(step)
      }
      introRaf = requestAnimationFrame(step)
    }

    rebuild()
    const ro = new ResizeObserver(() => rebuild())
    ro.observe(host)
    // The headline rises in on load, so measure it again once it has settled.
    const settle = setTimeout(rebuild, 1000)
    document.fonts?.ready.then(rebuild)
    if (intro) introTimer = setTimeout(playIntro, 1150)
    host.addEventListener('pointermove', move, { passive: true })
    host.addEventListener('pointerleave', leave)

    return () => {
      cancelAnimationFrame(raf)
      cancelAnimationFrame(introRaf)
      clearTimeout(settle)
      clearTimeout(introTimer)
      ro.disconnect()
      host.removeEventListener('pointermove', move)
      host.removeEventListener('pointerleave', leave)
    }
  }, [hostRef, radius, intro])

  return (
    <>
      <svg width="0" height="0" aria-hidden="true" focusable="false" style={{ position: 'absolute' }}>
        <filter id="sb-goo" colorInterpolationFilters="sRGB">
          <feGaussianBlur in="SourceGraphic" stdDeviation="14" result="b" />
          <feColorMatrix in="b" values="1 0 0 0 0  0 1 0 0 0  0 0 1 0 0  0 0 0 26 -11" />
        </filter>
      </svg>
      <canvas ref={canvasRef} className="sb-reveal-canvas" aria-hidden="true" />
    </>
  )
}
