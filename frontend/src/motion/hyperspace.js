// Hyperspace: star streaks that rush out from a point. `warp()` plays one full-screen jump, used when a
// build starts or when you head off to paint a new sign. `createTunnel()` runs the endless version
// behind the finale on Home, a corridor of sign frames whose speed follows your scroll.
import { prefersReducedMotion } from '../ui.js'

const GILT = [231, 181, 81]
const PAPER = [244, 240, 231]
const ENAMEL = [122, 172, 246]

function makeStars(n) {
  return Array.from({ length: n }, () => ({
    a: Math.random() * Math.PI * 2,
    d: 0.02 + Math.random() * 0.98, // depth, 0 is far
    c: Math.random() < 0.18 ? GILT : Math.random() < 0.3 ? ENAMEL : PAPER,
  }))
}

/**
 * One jump to light speed over the whole window. Resolves when the screen is at its brightest, so the
 * caller can change page behind the flash; the overlay then fades by itself. Reduced motion: resolves
 * at once and draws nothing.
 */
export function warp({ x, y, duration = 900 } = {}) {
  if (prefersReducedMotion() || typeof document === 'undefined') return Promise.resolve()
  const dpr = Math.min(window.devicePixelRatio || 1, 1.5)
  const W = window.innerWidth
  const H = window.innerHeight
  const cx = x ?? W / 2
  const cy = y ?? H / 2
  const canvas = document.createElement('canvas')
  canvas.className = 'sb-warp'
  canvas.setAttribute('aria-hidden', 'true')
  canvas.width = W * dpr
  canvas.height = H * dpr
  document.body.appendChild(canvas)
  const ctx = canvas.getContext('2d')
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
  const stars = makeStars(Math.round(Math.min(420, (W * H) / 3200)))
  const reach = Math.hypot(Math.max(cx, W - cx), Math.max(cy, H - cy))
  const start = performance.now()

  return new Promise((resolve) => {
    let resolved = false
    const frame = (now) => {
      const t = Math.min(1, (now - start) / duration)
      // Ink rolls in, the stars stretch, and the last fifth is a flash of paper.
      const speed = t ** 2.4
      const ground = Math.min(1, t * 3.2)
      ctx.globalCompositeOperation = 'source-over'
      ctx.clearRect(0, 0, W, H)
      ctx.fillStyle = `rgba(7, 12, 23, ${(ground * 0.96).toFixed(3)})`
      ctx.fillRect(0, 0, W, H)
      ctx.lineCap = 'round'
      for (const s of stars) {
        const r0 = s.d * reach * (0.15 + speed * 0.9)
        const len = 2 + speed * reach * 0.55 * s.d
        const ca = Math.cos(s.a)
        const sa = Math.sin(s.a)
        ctx.strokeStyle = `rgba(${s.c[0]}, ${s.c[1]}, ${s.c[2]}, ${(Math.min(1, ground * 1.4) * (0.35 + s.d * 0.65)).toFixed(3)})`
        ctx.lineWidth = 0.6 + s.d * 1.6
        ctx.beginPath()
        ctx.moveTo(cx + ca * r0, cy + sa * r0)
        ctx.lineTo(cx + ca * (r0 + len), cy + sa * (r0 + len))
        ctx.stroke()
      }
      if (t > 0.8) {
        ctx.fillStyle = `rgba(249, 245, 236, ${((t - 0.8) / 0.2).toFixed(3)})`
        ctx.fillRect(0, 0, W, H)
      }
      if (t < 1) {
        requestAnimationFrame(frame)
      } else {
        if (!resolved) { resolved = true; resolve() }
        canvas.classList.add('is-out')
        setTimeout(() => canvas.remove(), 600)
      }
    }
    requestAnimationFrame(frame)
    setTimeout(() => { if (!resolved) { resolved = true; resolve() } }, duration + 400)
  })
}

/**
 * The endless tunnel on a canvas. Returns { setBoost(0..1), stop() }. It only draws while the canvas is
 * on screen and the tab is visible. Reduced motion: one still frame.
 */
export function createTunnel(canvas) {
  const ctx = canvas.getContext('2d')
  const dpr = Math.min(window.devicePixelRatio || 1, 1.5)
  let W = 0
  let H = 0
  let raf = 0
  let visible = false
  let boost = 0
  let shown = 0
  let last = 0
  const stars = makeStars(260)
  const FRAMES = 14
  let travel = 0

  const size = () => {
    const r = canvas.getBoundingClientRect()
    W = r.width
    H = r.height
    canvas.width = Math.round(W * dpr)
    canvas.height = Math.round(H * dpr)
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
  }

  const draw = (dt) => {
    shown += (boost - shown) * Math.min(1, dt * 3)
    const speed = 0.06 + shown * 0.9
    travel = (travel + speed * dt) % 1
    const cx = W / 2
    const cy = H / 2
    const reach = Math.hypot(cx, cy)
    ctx.clearRect(0, 0, W, H)
    ctx.lineCap = 'round'

    for (const s of stars) {
      s.d += speed * dt * (0.25 + s.d)
      if (s.d > 1) { s.d = 0.02; s.a = Math.random() * Math.PI * 2 }
      const r0 = s.d ** 2 * reach * 1.2
      const len = 1 + shown * 120 * s.d ** 2
      const ca = Math.cos(s.a)
      const sa = Math.sin(s.a)
      ctx.strokeStyle = `rgba(${s.c[0]}, ${s.c[1]}, ${s.c[2]}, ${(0.15 + s.d * 0.7).toFixed(3)})`
      ctx.lineWidth = 0.5 + s.d * 1.4
      ctx.beginPath()
      ctx.moveTo(cx + ca * r0, cy + sa * r0)
      ctx.lineTo(cx + ca * (r0 + len), cy + sa * (r0 + len))
      ctx.stroke()
    }

    // Sign frames: rounded plates with a gilt pinstripe, flying towards you down the corridor.
    const aspect = Math.min(1.9, Math.max(1.2, W / Math.max(1, H)))
    for (let i = FRAMES - 1; i >= 0; i--) {
      const z = ((i + travel * 1) / FRAMES) // 0 far, 1 at the viewer
      const persp = z ** 3
      const hh = 24 + persp * H * 1.6
      const ww = hh * aspect
      const alpha = Math.min(1, z * 2.2) * (1 - Math.max(0, (z - 0.86) / 0.14))
      if (alpha <= 0.01) continue
      ctx.strokeStyle = `rgba(231, 181, 81, ${(alpha * 0.85).toFixed(3)})`
      ctx.lineWidth = 0.6 + persp * 2.4
      roundRect(ctx, cx - ww / 2, cy - hh / 2, ww, hh, 4 + persp * 10)
      ctx.stroke()
      ctx.strokeStyle = `rgba(244, 240, 231, ${(alpha * 0.22).toFixed(3)})`
      ctx.lineWidth = 0.5 + persp
      const inset = 4 + persp * 18
      roundRect(ctx, cx - ww / 2 + inset, cy - hh / 2 + inset, ww - inset * 2, hh - inset * 2, 2 + persp * 6)
      ctx.stroke()
    }
  }

  const loop = (now) => {
    raf = 0
    const dt = last ? Math.min(0.05, (now - last) / 1000) : 1 / 60
    last = now
    draw(dt)
    if (visible && document.visibilityState === 'visible') raf = requestAnimationFrame(loop)
    else last = 0
  }
  const start = () => { if (!raf) raf = requestAnimationFrame(loop) }

  size()
  const reduce = prefersReducedMotion()
  if (reduce) {
    draw(0.016)
    return { setBoost() {}, stop() {} }
  }
  const ro = new ResizeObserver(() => { size(); if (!visible) draw(0) })
  ro.observe(canvas)
  const io = new IntersectionObserver(([e]) => { visible = e.isIntersecting; if (visible) start() })
  io.observe(canvas)
  const vis = () => { if (visible) start() }
  document.addEventListener('visibilitychange', vis)

  return {
    setBoost(b) { boost = Math.max(0, Math.min(1, b)) },
    stop() {
      cancelAnimationFrame(raf)
      ro.disconnect()
      io.disconnect()
      document.removeEventListener('visibilitychange', vis)
    },
  }
}

function roundRect(ctx, x, y, w, h, r) {
  ctx.beginPath()
  if (ctx.roundRect) { ctx.roundRect(x, y, w, h, r); return }
  ctx.rect(x, y, w, h)
}
