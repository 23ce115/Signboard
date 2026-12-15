// Clip-path reveals. Any element with class "sb-reveal" (or "sb-reveal-up", "sb-reveal-side") starts
// clipped away and wipes into view the first time it scrolls on screen. The CSS only hides elements once
// this script has marked <html> with "js", so without JavaScript, or with reduced motion,
// everything is simply visible.
import { useEffect } from 'react'
import { prefersReducedMotion } from '../ui.js'

const SELECTOR = '.sb-reveal, .sb-reveal-up, .sb-reveal-side'

export function useReveals(rootRef) {
  useEffect(() => {
    const root = rootRef.current
    if (!root || prefersReducedMotion() || !('IntersectionObserver' in window)) return undefined
    document.documentElement.classList.add('js')

    const io = new IntersectionObserver((entries) => {
      for (const e of entries) {
        if (e.isIntersecting) {
          e.target.classList.add('is-in')
          io.unobserve(e.target)
        }
      }
    }, { rootMargin: '0px 0px -8% 0px', threshold: 0.01 })

    const seen = new WeakSet()
    const scan = () => {
      root.querySelectorAll(SELECTOR).forEach((el) => {
        if (seen.has(el)) return
        seen.add(el)
        io.observe(el)
      })
    }
    scan()
    const mo = new MutationObserver(scan)
    mo.observe(root, { childList: true, subtree: true })
    return () => { io.disconnect(); mo.disconnect() }
  }, [rootRef])
}
