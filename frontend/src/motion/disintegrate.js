// Particle disintegration. Breaks an element into specks that drift off on the wind, left edge first,
// like it is being blown away. The element itself is hidden by the caller; this only draws the specks,
// on a temporary full-window canvas that ignores the pointer. Colours are read from the element so the
// dust matches the chip in either theme. Reduced motion: nothing is drawn.
import { prefersReducedMotion } from '../ui.js'

function colourOf(value, fallback) {
  return value && value !== 'rgba(0, 0, 0, 0)' && value !== 'transparent' ? value : fallback
}

export function disintegrate(el, { duration = 1100 } = {}) {
  if (!el || prefersReducedMotion()) return
  const r = el.getBoundingClientRect()
  if (r.width < 2 || r.height < 2) return
  const cs = getComputedStyle(el)
  const ground = colourOf(cs.backgroundColor, getComputedStyle(document.body).backgroundColor)
  const ink = cs.color
  const rule = colourOf(cs.borderTopColor, ink)

  const dpr = Math.min(window.devicePixelRatio || 1, 1.5)
  const W = window.innerWidth
  const H = window.innerHeight
  const canvas = document.createElement('canvas')
  canvas.className = 'sb-dust'
  canvas.setAttribute('aria-hidden', 'true')
  canvas.width = W * dpr
  canvas.height = H * dpr
  document.body.appendChild(canvas)
  const ctx = canvas.getContext('2d')
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0)

  // A grid of specks over the element: mostly its ground, some ink where text would be, its border on the edge.
  const cell = Math.max(2, Math.round(Math.sqrt((r.width * r.height) / 2600)))
  const specks = []
  for (let y = 0; y < r.height; y += cell) {
    for (let x = 0; x < r.width; x += cell) {
      const edge = x < cell || y < cell || x > r.width - cell * 2 || y > r.height - cell * 2
      const textish = y > r.height * 0.25 && y < r.height * 0.75 && x > r.width * 0.18 && Math.random() < 0.1
      specks.push({
        x: r.left + x,
        y: r.top + y,
        c: edge ? rule : textish ? ink : ground,
        delay: (x / r.width) * 0.45 + Math.random() * 0.12,
        vx: 0.6 + Math.random() * 1.8,
        vy: -0.8 - Math.random() * 1.6,
        spin: Math.random() * 0.4,
      })
    }
  }

  const start = performance.now()
  const frame = (now) => {
    const t = (now - start) / duration
    ctx.clearRect(0, 0, W, H)
    let any = false
    for (const s of specks) {
      const local = Math.max(0, (t - s.delay) / (1 - s.delay * 0.6))
      if (local >= 1) continue
      any = true
      const e = local * local
      const dx = s.vx * e * 90 + Math.sin(local * 6 + s.spin * 10) * 4 * local
      const dy = s.vy * e * 60
      ctx.globalAlpha = 1 - local
      ctx.fillStyle = s.c
      const size = cell * (1 - local * 0.6)
      ctx.fillRect(s.x + dx, s.y + dy, size, size)
    }
    ctx.globalAlpha = 1
    if (any && t < 2) requestAnimationFrame(frame)
    else canvas.remove()
  }
  requestAnimationFrame(frame)
}
