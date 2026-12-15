import { useEffect, useRef } from 'react'
import { prefersReducedMotion } from '../ui.js'

/**
 * A two-sided sign you can spin. Drag sideways to turn it; let go and it keeps the speed of your flick,
 * slows with friction, then settles on whichever face is nearest. A click or a key press gives it a turn.
 * The angle lives in a ref and is written straight to the transform, so a spin never re-renders React.
 * Reduced motion: the sign still turns over on click, without the spin.
 */
export default function SpinSign({ front, back, label = 'Turn the sign over' }) {
  const cardRef = useRef(null)
  const btnRef = useRef(null)

  useEffect(() => {
    const card = cardRef.current
    const btn = btnRef.current
    if (!card || !btn) return undefined
    let angle = 0
    let vel = 0 // degrees per frame at 60fps
    let raf = 0
    let dragging = false
    let moved = 0
    let lastX = 0
    let lastT = 0
    const reduce = () => prefersReducedMotion()

    const apply = () => {
      // A slight lean into the turn reads as weight.
      const lean = Math.max(-8, Math.min(8, vel * 0.35))
      card.style.transform = `rotateY(${angle.toFixed(2)}deg) rotateZ(${(-lean * 0.25).toFixed(2)}deg)`
      const face = ((Math.round(angle / 180) % 2) + 2) % 2
      btn.setAttribute('aria-pressed', face === 1 ? 'true' : 'false')
    }

    const tick = () => {
      raf = 0
      if (dragging) return
      if (Math.abs(vel) > 0.6) {
        angle += vel
        vel *= 0.955
      } else {
        // Spring to the nearest face.
        const target = Math.round(angle / 180) * 180
        const force = (target - angle) * 0.09
        vel = (vel + force) * 0.78
        angle += vel
        if (Math.abs(target - angle) < 0.05 && Math.abs(vel) < 0.05) {
          angle = target
          vel = 0
          apply()
          return
        }
      }
      apply()
      raf = requestAnimationFrame(tick)
    }
    const run = () => { if (!raf) raf = requestAnimationFrame(tick) }

    const turn = (dir = 1) => {
      if (reduce()) {
        angle = Math.round(angle / 180) * 180 + 180 * dir
        vel = 0
        card.classList.add('is-instant')
        apply()
        requestAnimationFrame(() => card.classList.remove('is-instant'))
        return
      }
      vel += 13 * dir
      run()
    }

    const down = (e) => {
      if (e.button !== undefined && e.button !== 0) return
      dragging = true
      moved = 0
      lastX = e.clientX
      lastT = performance.now()
      vel = 0
      btn.setPointerCapture?.(e.pointerId)
    }
    const move = (e) => {
      if (!dragging) return
      const dx = e.clientX - lastX
      const now = performance.now()
      const dt = Math.max(1, now - lastT)
      moved += Math.abs(dx)
      if (reduce()) return
      angle += dx * 0.6
      vel = vel * 0.5 + ((dx * 0.6) / dt) * 16.7 * 0.5
      lastX = e.clientX
      lastT = now
      apply()
    }
    const up = () => {
      if (!dragging) return
      dragging = false
      if (moved < 4) { turn(1); return }
      if (reduce()) { turn(Math.sign(moved) || 1); return }
      if (performance.now() - lastT > 90) vel = 0 // held still before letting go
      run()
    }
    const key = (e) => {
      if (e.key === 'ArrowLeft') { e.preventDefault(); turn(-1) }
      if (e.key === 'ArrowRight') { e.preventDefault(); turn(1) }
    }
    const click = (e) => { if (e.detail === 0) turn(1) } // keyboard activation of the button

    btn.addEventListener('pointerdown', down)
    btn.addEventListener('pointermove', move)
    btn.addEventListener('pointerup', up)
    btn.addEventListener('pointercancel', up)
    btn.addEventListener('keydown', key)
    btn.addEventListener('click', click)
    apply()
    return () => {
      cancelAnimationFrame(raf)
      btn.removeEventListener('pointerdown', down)
      btn.removeEventListener('pointermove', move)
      btn.removeEventListener('pointerup', up)
      btn.removeEventListener('pointercancel', up)
      btn.removeEventListener('keydown', key)
      btn.removeEventListener('click', click)
    }
  }, [])

  return (
    <button ref={btnRef} type="button" className="sb-spin" aria-label={label} aria-pressed="false">
      <span ref={cardRef} className="sb-spin-card">
        <span className="sb-spin-face is-front">{front}</span>
        <span className="sb-spin-face is-back" aria-hidden="true">{back}</span>
      </span>
    </button>
  )
}
