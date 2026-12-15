import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api } from '../api.js'
import { ErrorAlert, Skeleton } from '../components/Status.jsx'
import Icon from '../components/Icon.jsx'
import SignPlate from '../components/SignPlate.jsx'
import { timeAgo, useReducedMotion } from '../ui.js'
import LiquidReveal from '../motion/LiquidReveal.jsx'
import SpinSign from '../motion/SpinSign.jsx'
import Flythrough from '../motion/Flythrough.jsx'
import Magnet from '../motion/Magnet.jsx'
import { createTunnel, warp } from '../motion/hyperspace.js'

const STEPS = [
  { icon: 'note', title: 'Add your sources', text: 'Links, notes, menu photos and gallery shots. Whatever you have.' },
  { icon: 'check', title: 'Confirm the facts', text: 'If sources disagree, you choose. Nothing is made up.' },
  { icon: 'brush', title: 'Edit it live', text: 'Click any text to change it, drag sections, rewrite with AI.' },
  { icon: 'globe', title: 'Publish', text: 'Your site goes live at a public link that works on any phone.' },
]

// Placeholder trades for the hero sign. Categories only: no invented businesses.
const TRADES = ['bakery', 'barbershop', 'ceramics studio', 'bike shop', 'café', 'florist']

/** The hero sign repaints its trade every few seconds while it is on screen and the tab is visible. */
function HeroSign() {
  const reduce = useReducedMotion()
  const [i, setI] = useState(0)
  const ref = useRef(null)
  const visible = useRef(true)

  useEffect(() => {
    if (reduce) return undefined
    const io = new IntersectionObserver(([e]) => { visible.current = e.isIntersecting })
    if (ref.current) io.observe(ref.current)
    const t = setInterval(() => {
      if (visible.current && document.visibilityState === 'visible') setI((n) => (n + 1) % TRADES.length)
    }, 2800)
    return () => { clearInterval(t); io.disconnect() }
  }, [reduce])

  return (
    <div className="sb-hero-sign" ref={ref}>
      <span className="sb-hanger left" aria-hidden="true" />
      <span className="sb-hanger right" aria-hidden="true" />
      <div className="sb-swing">
        <SpinSign
          label="Turn the sign over. Drag or flick it to spin."
          front={(
            <SignPlate size="hero">
              <div className="sb-plate-kicker">Your</div>
              <div className="sb-plate-name sb-plate-trade">
                <span key={TRADES[i]} className="sb-repaint">{TRADES[i]}</span>
              </div>
              <div className="sb-plate-rule" aria-hidden="true" />
              <div className="sb-plate-city">on your street, in your city</div>
            </SignPlate>
          )}
          back={(
            <SignPlate size="hero" className="is-reverse">
              <div className="sb-plate-kicker">Come in, we are</div>
              <div className="sb-plate-name">Open</div>
              <div className="sb-plate-rule" aria-hidden="true" />
              <div className="sb-plate-city">on every phone, all day and night</div>
            </SignPlate>
          )}
        />
      </div>
      <p className="sb-hero-sign-hint" aria-hidden="true">Flick the sign</p>
    </div>
  )
}

/** The hidden layer under the night hero: the headline painted in gilt on enamel, with a fine pinstripe. */
function paintHero(ctx, w, h, host) {
  ctx.fillStyle = '#194CB1'
  ctx.fillRect(0, 0, w, h)
  ctx.strokeStyle = 'rgba(231, 181, 81, 0.16)'
  ctx.lineWidth = 1
  for (let x = -h; x < w; x += 14) {
    ctx.beginPath()
    ctx.moveTo(x, h)
    ctx.lineTo(x + h, 0)
    ctx.stroke()
  }
  const hr = host.getBoundingClientRect()
  host.querySelectorAll('.sb-hero-head .sb-line > span').forEach((el) => {
    const r = el.getBoundingClientRect()
    const cs = getComputedStyle(el)
    const size = parseFloat(cs.fontSize)
    ctx.font = `${cs.fontWeight} ${size}px ${cs.fontFamily}`
    ctx.textBaseline = 'alphabetic'
    const m = ctx.measureText(el.textContent)
    const asc = m.fontBoundingBoxAscent ?? size * 0.8
    const desc = m.fontBoundingBoxDescent ?? size * 0.2
    const lh = parseFloat(cs.lineHeight) || size
    // getBoundingClientRect includes any rise-in transform; the reveal is redrawn once it settles.
    const base = r.top - hr.top + (lh - (asc + desc)) / 2 + asc
    ctx.fillStyle = '#E7B551'
    ctx.fillText(el.textContent, r.left - hr.left, base)
  })
}

/** The last screen on Home: a corridor of signs that speeds up as you reach it, and one way forward. */
function Finale() {
  const canvasRef = useRef(null)
  const secRef = useRef(null)
  const navigate = useNavigate()
  useEffect(() => {
    const t = createTunnel(canvasRef.current)
    const sec = secRef.current
    const onScroll = () => {
      const r = sec.getBoundingClientRect()
      const vh = window.innerHeight
      t.setBoost(1 - Math.max(0, Math.min(1, (r.top) / vh)) ** 0.7 * 0.9)
    }
    window.addEventListener('scroll', onScroll, { passive: true })
    onScroll()
    return () => { t.stop(); window.removeEventListener('scroll', onScroll) }
  }, [])

  const go = async (e) => {
    e.preventDefault()
    const r = e.currentTarget.getBoundingClientRect()
    await warp({ x: r.left + r.width / 2, y: r.top + r.height / 2 })
    navigate('/new')
  }

  return (
    <section ref={secRef} className="sb-finale sb-night" aria-labelledby="finale-head">
      <canvas ref={canvasRef} className="sb-finale-canvas" aria-hidden="true" />
      <div className="sb-finale-copy">
        <h2 id="finale-head" className="sb-display-xl">Your sign is <mark className="sb-mark">one name</mark> away.</h2>
        <p className="sb-standfirst">Type it, add what you have, and watch it go up.</p>
        <Magnet padding={90} magnetStrength={3} maxOffset={16}>
          <Link to="/new" className="btn btn-sb btn-lg" onClick={go}>
            <span>Paint my sign</span><Icon name="arrowRight" className="sb-nudge" />
          </Link>
        </Magnet>
      </div>
    </section>
  )
}

export default function HomePage() {
  const [sites, setSites] = useState(null)
  const [error, setError] = useState(null)

  const load = useCallback(() => {
    setError(null)
    setSites(null)
    api.listSites().then(setSites).catch(setError)
  }, [])
  useEffect(load, [load])

  const hasSites = sites && sites.length > 0
  const heroRef = useRef(null)
  const reduce = useReducedMotion()

  return (
    <div className="sb-page sb-home">
      <section className="sb-hero sb-night" ref={heroRef}>
        <LiquidReveal hostRef={heroRef} paint={paintHero} />
        <div className="sb-hero-copy">
          <h1 className="sb-display-xl sb-hero-head">
            <span className="sb-line"><span>Your business,</span></span>{' '}
            <span className="sb-line"><span>online by</span></span>{' '}
            <span className="sb-line"><span>lunchtime.</span></span>
          </h1>
          <p className="sb-hero-hint" aria-hidden="true">Move across the headline to paint it.</p>
          <p className="sb-standfirst sb-hero-lede">
            Type a name and a city. Signboard finds the facts, writes the site, and waits for your word before it goes live.
          </p>
          <div className="sb-actions sb-hero-actions">
            <Magnet padding={70} magnetStrength={3} maxOffset={12}>
              <Link to="/new" className="btn btn-sb btn-lg">
                <span>Build my website</span><Icon name="arrowRight" className="sb-nudge" />
              </Link>
            </Magnet>
            {hasSites && <a href="#sites" className="btn btn-ghost">See your sites</a>}
          </div>
        </div>
        <HeroSign />
      </section>

      {reduce ? (
        <section className="sb-route" aria-labelledby="how">
          <h2 id="how" className="sb-display-m">From a name to a live site</h2>
          <ol className="sb-route-steps">
            {STEPS.map((s, i) => (
              <li key={s.title}>
                <div className="sb-route-mark">
                  <span className="sb-route-n">{i + 1}</span>
                </div>
                <h3 className="sb-route-title"><span className="sb-route-icon"><Icon name={s.icon} /></span>{s.title}</h3>
                <p className="sb-body-s">{s.text}</p>
              </li>
            ))}
          </ol>
        </section>
      ) : (
        <Flythrough title="From a name to a live site" steps={STEPS} />
      )}

      <section id="sites" className="sb-section" aria-labelledby="sites-head">
        <div className="sb-section-bar sb-reveal">
          <div>
            <h2 id="sites-head" className="sb-display-l">Your sites</h2>
            <p className="sb-caption">{sites ? `${sites.length} site${sites.length === 1 ? '' : 's'}` : 'Loading your sites'}</p>
          </div>
          {hasSites && (
            <Link to="/new" className="btn btn-ghost"><Icon name="plus" /><span>Create a site</span></Link>
          )}
        </div>

        <ErrorAlert error={error} onRetry={load} />

        {!sites && !error && (
          <div className="sb-site-grid" aria-busy="true">
            {[0, 1, 2].map((i) => (
              <div key={i} className="sb-site-tile is-skeleton">
                <Skeleton height={176} />
                <Skeleton width="45%" className="mt-3" />
              </div>
            ))}
          </div>
        )}

        {sites && sites.length === 0 && (
          <div className="sb-empty">
            <SignPlate size="md" blank name="Your first sign" city="Still unpainted" />
            <div className="sb-empty-text">
              <h3 className="sb-heading">No sites yet</h3>
              <p className="sb-body">Your first website is a business name away. Adding what you know takes about two minutes.</p>
              <Link to="/new" className="btn btn-ghost"><Icon name="brush" /><span>Create your first site</span></Link>
            </div>
          </div>
        )}

        {hasSites && (
          <ul className="sb-site-grid">
            {sites.map((s, i) => (
              <li key={s.id} className="sb-genie" style={{ '--i': Math.min(i, 8) }}>
                <Link to={`/sites/${s.id}`} className="sb-site-tile">
                  <SignPlate size="md" name={s.businessName} city={s.city} />
                  <div className="sb-site-meta">
                    <span className={`sb-tag ${s.status === 'published' ? 'is-positive' : ''}`}>{s.status === 'published' ? 'Live' : 'Draft'}</span>
                    <span className="sb-caption">Updated {timeAgo(s.updatedAt)}</span>
                    <span className="sb-site-open"><span>Open</span><Icon name="arrowRight" size={16} className="sb-nudge" /></span>
                  </div>
                  <div className="sb-site-slug">/s/{s.slug}</div>
                </Link>
              </li>
            ))}
            <li className="sb-genie" style={{ '--i': Math.min(sites.length, 8) }}>
              <Link to="/new" className="sb-site-tile is-new">
                <div className="sb-plate is-md is-dashed">
                  <div className="sb-plate-inner">
                    <Icon name="plus" size={28} />
                    <div className="sb-plate-city">Paint a new sign</div>
                  </div>
                </div>
              </Link>
            </li>
          </ul>
        )}
      </section>

      <Finale />
    </div>
  )
}
