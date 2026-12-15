import { useEffect, useRef } from 'react'
import Icon from '../components/Icon.jsx'

/**
 * A scroll-pinned 3D flythrough. The section is several screens tall; its stage sticks to the viewport
 * while you scroll, and scrolling moves a camera down a street of signs, one per step, so each sign comes
 * towards you and slides past. Transforms are written straight to the DOM from one rAF per scroll.
 * Only rendered when motion is allowed; the caller shows a plain list otherwise.
 */
const GAP = 1100 // distance between signs along the street, in px of translateZ

export default function Flythrough({ title, steps }) {
  const secRef = useRef(null)
  const itemsRef = useRef([])
  const floorRef = useRef(null)
  const barRef = useRef(null)

  useEffect(() => {
    const sec = secRef.current
    if (!sec) return undefined
    let raf = 0
    const travel = GAP * (steps.length - 1) + 700

    const draw = () => {
      raf = 0
      const r = sec.getBoundingClientRect()
      const vh = window.innerHeight
      const p = Math.min(1, Math.max(0, -r.top / Math.max(1, r.height - vh)))
      const cam = p * travel
      // On a phone the street is narrow: signs stay closer to the middle.
      const spread = window.innerWidth < 640 ? 0.3 : 1
      itemsRef.current.forEach((el, i) => {
        if (!el) return
        const z = -i * GAP + cam
        const side = i % 2 === 0 ? -1 : 1
        // Signs start near the middle of the street and swing out to the side as they pass.
        const near = Math.max(0, Math.min(1, (z + GAP) / GAP))
        const x = side * (13 + near * 15) * spread
        const fadeIn = Math.max(0, Math.min(1, (z + GAP * 2.4) / (GAP * 1.2)))
        const fadeOut = 1 - Math.max(0, Math.min(1, (z - 160) / 420))
        el.style.transform = `translate3d(${x}vw, 0, ${z.toFixed(1)}px) rotateY(${(side * -(0.3 + near) * 9).toFixed(2)}deg)`
        el.style.opacity = (fadeIn * fadeOut).toFixed(3)
        el.style.visibility = fadeIn * fadeOut < 0.01 ? 'hidden' : 'visible'
      })
      if (floorRef.current) floorRef.current.style.backgroundPositionY = `${(cam * 0.9).toFixed(1)}px`
      if (barRef.current) barRef.current.style.transform = `scaleX(${p.toFixed(4)})`
    }
    const onScroll = () => { if (!raf) raf = requestAnimationFrame(draw) }

    let listening = false
    const io = new IntersectionObserver(([e]) => {
      if (e.isIntersecting && !listening) {
        window.addEventListener('scroll', onScroll, { passive: true })
        window.addEventListener('resize', onScroll)
        listening = true
        onScroll()
      } else if (!e.isIntersecting && listening) {
        window.removeEventListener('scroll', onScroll)
        window.removeEventListener('resize', onScroll)
        listening = false
      }
    })
    io.observe(sec)
    draw()
    return () => {
      cancelAnimationFrame(raf)
      io.disconnect()
      window.removeEventListener('scroll', onScroll)
      window.removeEventListener('resize', onScroll)
    }
  }, [steps.length])

  return (
    <section ref={secRef} className="sb-fly" style={{ '--fly-steps': steps.length }} aria-labelledby="how">
      <div className="sb-fly-stage">
        <div className="sb-fly-head">
          <h2 id="how" className="sb-display-l">{title}</h2>
          <div className="sb-fly-progress" aria-hidden="true"><span ref={barRef} /></div>
        </div>
        <div className="sb-fly-world" aria-hidden="false">
          <div ref={floorRef} className="sb-fly-floor" aria-hidden="true" />
          <ol className="sb-fly-steps">
            {steps.map((s, i) => (
              <li key={s.title} ref={(el) => { itemsRef.current[i] = el }} className="sb-fly-item">
                <div className="sb-fly-plate">
                  <span className="sb-screw tl" aria-hidden="true" />
                  <span className="sb-screw tr" aria-hidden="true" />
                  <span className="sb-screw bl" aria-hidden="true" />
                  <span className="sb-screw br" aria-hidden="true" />
                  <span className="sb-fly-n">{i + 1}</span>
                  <h3 className="sb-fly-title"><Icon name={s.icon} size={28} />{s.title}</h3>
                  <p className="sb-fly-text">{s.text}</p>
                </div>
              </li>
            ))}
          </ol>
        </div>
        <p className="sb-fly-hint sb-caption" aria-hidden="true">Keep scrolling</p>
      </div>
    </section>
  )
}
