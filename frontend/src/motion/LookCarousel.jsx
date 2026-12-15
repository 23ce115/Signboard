import { useEffect, useMemo, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { FONTS, LOOKS, LOOK_IDS } from '../site/looks.js'
import Icon from '../components/Icon.jsx'
import { prefersReducedMotion } from '../ui.js'

/**
 * The looks on a turning drum. Every design look is a card on the side of a cylinder; drag or flick to
 * turn it (it carries on with your speed, then snaps to the nearest card), or use the arrows and the
 * arrow keys. The card at the front opens the preview in that look. Each card is set in its own display
 * font and colours, so you see the look before you open it.
 * Reduced motion: the drum turns without the spin, card to card.
 */
export default function LookCarousel({ siteId, current }) {
  const ids = LOOK_IDS
  const n = ids.length
  const step = 360 / n
  const [front, setFront] = useState(() => Math.max(0, ids.indexOf(current)))
  const drumRef = useRef(null)
  const sceneRef = useRef(null)
  const state = useRef({ angle: -Math.max(0, ids.indexOf(current)) * step, vel: 0, raf: 0, dragging: false })

  // Load each look's display font for its card label, once.
  useEffect(() => {
    const id = 'sb-look-fonts'
    if (document.getElementById(id)) return
    const families = [...new Set(ids.map((k) => LOOKS[k].display[0]))].map((f) => FONTS[f]?.q).filter(Boolean)
    const link = document.createElement('link')
    link.id = id
    link.rel = 'stylesheet'
    link.href = `https://fonts.googleapis.com/css2?${families.map((q) => `family=${q}`).join('&')}&display=swap&text=${encodeURIComponent('ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz ')}`
    document.head.appendChild(link)
  }, [ids])

  useEffect(() => {
    const drum = drumRef.current
    const scene = sceneRef.current
    if (!drum || !scene) return undefined
    const s = state.current
    const apply = () => {
      drum.style.transform = `translateZ(calc(var(--drum-r) * -1)) rotateY(${s.angle.toFixed(2)}deg)`
      const idx = ((Math.round(-s.angle / step) % n) + n) % n
      setFront((f) => (f === idx ? f : idx))
    }
    const tick = () => {
      s.raf = 0
      if (s.dragging) return
      if (Math.abs(s.vel) > 0.5) {
        s.angle += s.vel
        s.vel *= 0.94
      } else {
        const target = Math.round(s.angle / step) * step
        s.vel = (s.vel + (target - s.angle) * 0.1) * 0.75
        s.angle += s.vel
        if (Math.abs(target - s.angle) < 0.05 && Math.abs(s.vel) < 0.05) { s.angle = target; s.vel = 0; apply(); return }
      }
      apply()
      s.raf = requestAnimationFrame(tick)
    }
    const run = () => { if (!s.raf) s.raf = requestAnimationFrame(tick) }
    s.go = (delta) => {
      if (prefersReducedMotion()) {
        s.angle = Math.round(s.angle / step) * step - delta * step
        apply()
        return
      }
      // A push whose glide covers about one card; the snap spring finishes it exactly.
      s.vel = -delta * step * 0.062
      run()
    }

    let lastX = 0
    let lastT = 0
    let moved = 0
    const down = (e) => {
      if (e.button !== undefined && e.button !== 0) return
      if (e.target.closest('a, button')) return
      s.dragging = true
      moved = 0
      lastX = e.clientX
      lastT = performance.now()
      s.vel = 0
      scene.setPointerCapture?.(e.pointerId)
      scene.classList.add('is-grabbing')
    }
    const move = (e) => {
      if (!s.dragging) return
      const dx = e.clientX - lastX
      const now = performance.now()
      moved += Math.abs(dx)
      const k = 0.28
      s.angle += dx * k
      s.vel = s.vel * 0.4 + ((dx * k) / Math.max(1, now - lastT)) * 16.7 * 0.6
      lastX = e.clientX
      lastT = now
      apply()
    }
    const up = () => {
      if (!s.dragging) return
      s.dragging = false
      scene.classList.remove('is-grabbing')
      if (performance.now() - lastT > 90) s.vel = 0
      if (prefersReducedMotion()) s.vel = 0
      run()
    }
    scene.addEventListener('pointerdown', down)
    scene.addEventListener('pointermove', move)
    scene.addEventListener('pointerup', up)
    scene.addEventListener('pointercancel', up)
    apply()
    return () => {
      cancelAnimationFrame(s.raf)
      scene.removeEventListener('pointerdown', down)
      scene.removeEventListener('pointermove', move)
      scene.removeEventListener('pointerup', up)
      scene.removeEventListener('pointercancel', up)
    }
  }, [n, step])

  const key = (e) => {
    if (e.key === 'ArrowLeft') { e.preventDefault(); state.current.go?.(-1) }
    if (e.key === 'ArrowRight') { e.preventDefault(); state.current.go?.(1) }
  }

  const cards = useMemo(() => ids.map((id, i) => {
    const look = LOOKS[id]
    const accents = Object.values(look.accents)
    const font = FONTS[look.display[0]]
    return { id, i, look, accents, fontFamily: `"${look.display[0]}", ${font?.fallback || 'serif'}`, weight: font?.weight || 400 }
  }), [ids])

  const frontId = ids[front]

  return (
    <div className="sb-drum-wrap" onKeyDown={key}>
      <div className="sb-drum-scene" ref={sceneRef} style={{ '--drum-n': n }}>
        <ul className="sb-drum" ref={drumRef} aria-label="Design looks">
          {cards.map((c) => (
            <li key={c.id} className={`sb-drum-card ${c.id === frontId ? 'is-front' : ''}`}
              style={{ '--k': c.i, '--paper': c.look.base.paper, '--ink': c.look.base.ink, '--rule': c.look.base.rule, '--accent': c.accents[0][0] }}
              aria-hidden={c.id !== frontId}>
              <div className="sb-drum-face">
                <span className="sb-drum-name" style={{ fontFamily: c.fontFamily, fontWeight: c.weight }}>{c.look.label}</span>
                <span className="sb-drum-swatches" aria-hidden="true">
                  {c.accents.map(([bg], j) => <span key={j} style={{ background: bg }} />)}
                </span>
                <span className="sb-drum-meta">{c.look.display[0]} with {c.look.body}</span>
                {c.id === current && <span className="sb-drum-pick">Chosen for you</span>}
              </div>
            </li>
          ))}
        </ul>
      </div>
      <div className="sb-drum-controls">
        <button type="button" className="btn btn-ghost btn-sm" onClick={() => state.current.go?.(-1)} aria-label="Previous look">
          <Icon name="arrowLeft" size={16} />
        </button>
        <div className="sb-drum-now" aria-live="polite">
          <span className="sb-caption">{front + 1} of {n}</span>
          <strong>{LOOKS[frontId].label}</strong>
        </div>
        <button type="button" className="btn btn-ghost btn-sm" onClick={() => state.current.go?.(1)} aria-label="Next look">
          <Icon name="arrowRight" size={16} />
        </button>
      </div>
      <div className="sb-sitepreview-row mt-3">
        <Link to={`/sites/${siteId}/preview${frontId === current ? '' : `?look=${frontId}`}`} className="btn btn-sb">
          <span>Preview in {LOOKS[frontId].label}</span><Icon name="arrowRight" className="sb-nudge" />
        </Link>
      </div>
    </div>
  )
}
