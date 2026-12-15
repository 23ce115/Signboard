import { useEffect, useMemo, useState } from 'react'
import { api } from '../api.js'
import { LOOKS } from '../site/looks.js'
import { ErrorAlert, Notice } from '../components/Status.jsx'
import Icon from '../components/Icon.jsx'
import BuildSwarm from '../motion/BuildSwarm.jsx'
import LookCarousel from '../motion/LookCarousel.jsx'
import Magnet from '../motion/Magnet.jsx'
import { warp } from '../motion/hyperspace.js'

const FIELD = {
  identity: { label: 'Business', question: 'More than one business has this name. Which one is yours?', blank: 'None of these is mine' },
  phone: { label: 'Phone', question: 'Your sources give different phone numbers. Which is right?', blank: 'Leave the phone number off' },
  email: { label: 'Email', question: 'Your sources give different email addresses. Which is right?', blank: 'Leave the email off' },
  address: { label: 'Address', question: 'Your sources give different addresses. Which is right?', blank: 'Leave the address off' },
  hours: { label: 'Opening hours', question: 'Your sources give different opening hours. Which are right?', blank: 'Leave the hours off' },
  website: { label: 'Website', question: 'Your sources give different websites. Which is yours?', blank: 'Leave the website off' },
}
const FACT_ORDER = ['phone', 'email', 'address', 'hours', 'website']

const STEP_WORD = {
  done: 'Done', running: 'Running', pending: 'Queued', skipped: 'Skipped', waiting: 'Waiting', failed: 'Failed',
}

function elapsed(from, to) {
  if (!from) return ''
  const s = Math.max(0, Math.round(((to ? new Date(to) : new Date()) - new Date(from)) / 1000))
  return s < 60 ? `${s}s` : `${Math.floor(s / 60)}m ${s % 60}s`
}

export default function ConfirmStep({ site, onChanged, reload }) {
  const build = site.content?.build
  const state = build?.state || 'idle'
  const [starting, setStarting] = useState(false)
  const [error, setError] = useState(null)

  const start = async (e) => {
    setStarting(true)
    setError(null)
    try {
      // The jump to light speed plays while the request goes out; the swarm is waiting on the other side.
      const r = e?.currentTarget?.getBoundingClientRect?.()
      const [updated] = await Promise.all([
        api.build(site.id),
        warp(r ? { x: r.left + r.width / 2, y: r.top + r.height / 2 } : {}),
      ])
      onChanged(updated)
    } catch (err) {
      setError(err)
    } finally {
      setStarting(false)
    }
  }

  if (state === 'idle') return <ReadyToBuild site={site} onStart={start} starting={starting} error={error} />

  return (
    <div className="row g-5">
      <div className="col-lg-4">
        <BuildTimeline build={build} />
        {state !== 'running' && (
          <button type="button" className="btn btn-ghost w-100 mt-4" onClick={start} disabled={starting}>
            <Icon name="refresh" /><span>{starting ? 'Starting' : 'Build again from scratch'}</span>
          </button>
        )}
      </div>
      <div className="col-lg-8">
        <ErrorAlert error={error} onClose={() => setError(null)} />
        {state === 'running' && <BuildSwarm site={site} build={build} />}
        {state === 'failed' && (
          <section className="sb-form-section">
            <h2 className="sb-display-m">The build stopped</h2>
            <p className="sb-standfirst">Nothing on your site was changed.</p>
            <Notice variant="danger">{build.error}</Notice>
            <button type="button" className="btn btn-sb" onClick={start} disabled={starting}>
              <Icon name="refresh" /><span>{starting ? 'Starting' : 'Try again'}</span>
            </button>
          </section>
        )}
        {state === 'needs_input' && <Questions site={site} onChanged={onChanged} />}
        {state === 'ready' && <Results site={site} />}
        <Warnings warnings={site.content?.warnings} />
      </div>
    </div>
  )
}

function ReadyToBuild({ site, onStart, starting, error }) {
  const count = (pred) => site.sources.filter(pred).length
  const stats = [
    { icon: 'note', n: count((s) => s.type === 'note'), label: 'notes' },
    { icon: 'link', n: count((s) => s.type === 'link'), label: 'links' },
    { icon: 'menu', n: count((s) => s.role === 'menu'), label: 'menu files' },
    { icon: 'image', n: count((s) => s.role === 'gallery' || s.role === 'team'), label: 'photos' },
  ]
  return (
    <section className="sb-build-start sb-card">
      <div className="sb-build-start-text">
        <h2 className="sb-display-m">Ready to build {site.businessName}</h2>
        <p className="sb-body">
          Signboard reads your files and links, researches the web, and checks every phone number, address and price
          against a real source. If two sources disagree, you choose.
        </p>
        <ErrorAlert error={error} />
        <div className="sb-actions">
          <Magnet padding={60} magnetStrength={3} maxOffset={10}>
            <button type="button" className="btn btn-sb btn-lg" onClick={onStart} disabled={starting}>
              <Icon name="brush" /><span>{starting ? 'Starting' : 'Build my site'}</span>
            </button>
          </Magnet>
          <span className="sb-caption">Usually takes under a minute.</span>
        </div>
      </div>
      <dl className="sb-stats">
        {stats.map((s) => (
          <div key={s.label}><dd>{s.n}</dd><dt><Icon name={s.icon} size={16} />{s.label}</dt></div>
        ))}
      </dl>
    </section>
  )
}

function BuildTimeline({ build }) {
  const [, tick] = useState(0)
  useEffect(() => {
    if (build.state !== 'running') return undefined
    const t = setInterval(() => tick((n) => n + 1), 1000)
    return () => clearInterval(t)
  }, [build.state])

  const steps = build.steps || []
  const done = steps.filter((s) => s.state === 'done' || s.state === 'skipped').length
  const pct = Math.round((done / Math.max(steps.length, 1)) * 100)
  const badge = { running: 'Building', ready: 'Built', needs_input: 'Needs you', failed: 'Stopped' }[build.state]
  const tone = { ready: 'is-positive', failed: 'is-critical', needs_input: 'is-caution' }[build.state] || ''

  return (
    <section className={`sb-timeline-wrap sb-card is-${build.state}`} aria-label="Build progress">
      <div className="sb-panel-head">
        <h2 className="sb-heading">Build</h2>
        <span className={`sb-tag ${tone}`}>{badge}</span>
      </div>
      <div className={`sb-meter ${build.state === 'running' ? 'is-live' : ''}`} role="progressbar" aria-label="Build progress" aria-valuemin={0} aria-valuemax={100} aria-valuenow={pct}>
        <span style={{ transform: `scaleX(${Math.max(pct, 4) / 100})` }} />
      </div>
      <p className="sb-caption mt-2">{elapsed(build.startedAt, build.state === 'running' ? null : build.finishedAt)}</p>
      <ol className="sb-timeline">
        {steps.map((s) => (
          <li key={s.key} className={`is-${s.state}`}>
            <div className="min-w-0">
              <div className="lbl">{s.label}</div>
              {s.detail && <div className="det">{s.detail}</div>}
            </div>
            <span className="sb-timeline-state">
              {s.state === 'done' && <Icon name="check" size={14} />}
              {STEP_WORD[s.state] || s.state}
            </span>
          </li>
        ))}
      </ol>
    </section>
  )
}

function SourceChips({ sources }) {
  if (!sources?.length) return null
  return (
    <ul className="sb-srcs" aria-label="Sources">
      {sources.map((s) => <li key={s} className="sb-src">{s}</li>)}
    </ul>
  )
}

function Questions({ site, onChanged }) {
  const open = useMemo(() => site.conflicts.filter((c) => c.resolvedValue === null), [site.conflicts])
  const [answers, setAnswers] = useState({})
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const answered = open.filter((c) => answers[c.id] !== undefined).length

  const submit = async () => {
    setBusy(true)
    setError(null)
    try {
      onChanged(await api.resolve(site.id, answers))
    } catch (err) {
      setError(err)
    } finally {
      setBusy(false)
    }
  }

  return (
    <section className="sb-form-section">
      <h2 className="sb-display-m">{open.length === 1 ? 'One quick question' : `${open.length} quick questions`}</h2>
      <p className="sb-standfirst">Signboard never guesses. Pick the right answer and it is remembered next time you build.</p>
      {open.map((c) => {
        const meta = FIELD[c.field] || { question: `Which ${c.field} is right?`, blank: 'Leave it blank' }
        return (
          <div key={c.id} className="sb-question sb-card sb-reveal-up">
            <p className="sb-q" id={`q${c.id}`}>{meta.question}</p>
            <div role="radiogroup" aria-labelledby={`q${c.id}`} className="sb-options">
              {c.options.map((o) => (
                <label key={o.value} className={`sb-option ${answers[c.id] === o.value ? 'on' : ''}`}>
                  <input type="radio" name={`c${c.id}`} checked={answers[c.id] === o.value}
                    onChange={() => setAnswers((a) => ({ ...a, [c.id]: o.value }))} />
                  <span className="radio" aria-hidden="true" />
                  <span className="min-w-0 flex-grow-1">
                    <span className="val">{o.value}</span>
                    <SourceChips sources={o.sources} />
                  </span>
                </label>
              ))}
              <label className={`sb-option subtle ${answers[c.id] === '' ? 'on' : ''}`}>
                <input type="radio" name={`c${c.id}`} checked={answers[c.id] === ''}
                  onChange={() => setAnswers((a) => ({ ...a, [c.id]: '' }))} />
                <span className="radio" />
                <span className="val">{meta.blank}</span>
              </label>
            </div>
          </div>
        )
      })}
      <ErrorAlert error={error} onClose={() => setError(null)} />
      <div className="sb-actions">
        <button type="button" className="btn btn-sb" disabled={busy || answered < open.length} onClick={submit}>
          <span>{busy ? 'Sending' : 'Continue building'}</span><Icon name="arrowRight" className="sb-nudge" />
        </button>
        <span className="sb-caption">{answered} of {open.length} answered{answered < open.length ? '. Answer every question to continue.' : ''}</span>
      </div>
    </section>
  )
}

function Results({ site }) {
  const { facts = {}, factSources = {}, menu, copy = {}, design } = site.content
  const sections = menu?.sections || []
  const chosen = Object.fromEntries(site.conflicts.filter((c) => c.field !== 'identity').map((c) => [c.field, c.resolvedValue]))
  const identity = site.conflicts.find((c) => c.field === 'identity')
  const sectionNames = ['menuTitle', 'galleryHeading', 'teamHeading', 'contactHeading'].map((k) => copy[k]).filter(Boolean)

  return (
    <div className="sb-results">
      <section className="sb-results-lead">
        <h2 className="sb-heading">Your wording</h2>
        <p className="sb-body-s sb-muted">Written by AI, then checked by code against your sources.</p>
        <div className="sb-preview">
          <p className="sb-preview-headline">{copy.heroHeadline}</p>
          <p className="sb-standfirst">{copy.heroSubheadline}</p>
          <p className="sb-preview-sub">{copy.aboutHeading}</p>
          {(copy.aboutText || '').split(/\n+/).map((p, i) => <p key={i} className="sb-body">{p}</p>)}
          {sectionNames.length > 0 && (
            <p className="sb-caption mt-3">Sections: {sectionNames.join(', ')}</p>
          )}
        </div>
      </section>

      <section className="sb-rule-section sb-reveal-up">
        <h2 className="sb-heading">Facts on your site</h2>
        <p className="sb-body-s sb-muted">Copied from your sources by code. The AI never writes these.</p>
        <dl className="sb-facts">
          {identity && identity.resolvedValue !== null && (
            <div className="sb-fact">
              <dt>Business</dt>
              <dd>
                <div className="v">{identity.resolvedValue || 'Not matched to any business found online'}</div>
                <span className="sb-tag is-enamel"><Icon name="check" size={12} />Your choice</span>
              </dd>
            </div>
          )}
          {FACT_ORDER.map((f) => (
            <div key={f} className={`sb-fact ${facts[f] ? '' : 'empty'}`}>
              <dt>{FIELD[f].label}</dt>
              <dd>
                <div className="v">{facts[f] || (chosen[f] === '' ? 'Left blank, as you chose' : 'Not found in any source, so it stays blank')}</div>
                {facts[f] && chosen[f] !== undefined && <span className="sb-tag is-enamel"><Icon name="check" size={12} />Your choice</span>}
                <SourceChips sources={factSources[f]} />
              </dd>
            </div>
          ))}
          {facts.socials?.length > 0 && (
            <div className="sb-fact">
              <dt>Social</dt>
              <dd className="sb-social">
                {facts.socials.map((s) => <a key={s.url} href={s.url} target="_blank" rel="noreferrer"><Icon name="globe" size={16} />{s.network}</a>)}
              </dd>
            </div>
          )}
        </dl>
      </section>

      <section className="sb-rule-section sb-reveal-up">
        <h2 className="sb-heading">{copy.menuTitle || 'Menu'}</h2>
        <p className="sb-body-s sb-muted">Items and prices exactly as your sources list them, tidied up.</p>
        {sections.length === 0 && <p className="file-row-empty">No menu or price list found. Upload one on the Sources step.</p>}
        {sections.map((s) => (
          <div key={s.title} className="sb-menu-section">
            <h3 className="sb-menu-cat">{s.title}</h3>
            {s.items.map((it) => (
              <div key={it.name} className="sb-menu-item">
                <div className="min-w-0">
                  <div className="n">{it.name}</div>
                  {it.description && <div className="d">{it.description}</div>}
                </div>
                <span className="lead-dots" aria-hidden="true" />
                <div className="p">{it.price || <span className="sb-muted">No price</span>}</div>
              </div>
            ))}
          </div>
        ))}
      </section>

      <section className="sb-rule-section sb-reveal-up">
        <h2 className="sb-heading">Design</h2>
        {design ? (
          <p className="sb-body">
            {LOOKS[design.look]?.label || design.lookLabel} look{design.reason ? `. ${design.reason.replace(/\.$/, '')}.` : '.'}
            {' '}Turn the drum to see the others.
          </p>
        ) : (
          <p className="sb-body">A look is chosen when you open the preview. Turn the drum to try one now.</p>
        )}
        <LookCarousel siteId={site.id} current={design?.look} />
        {site.status === 'published' && (
          <a href={site.publicPath} target="_blank" rel="noreferrer" className="btn btn-ghost mt-3">Open the public page</a>
        )}
        <p className="sb-caption mt-3">The live editor arrives in Phase 4. Your facts, wording and design are saved.</p>
      </section>
    </div>
  )
}

function Warnings({ warnings }) {
  if (!warnings?.length) return null
  return (
    <section className="sb-rule-section mt-5">
      <h2 className="sb-heading">Good to know</h2>
      <ul className="sb-warn-list">
        {warnings.map((w) => <li key={w}>{w}</li>)}
      </ul>
    </section>
  )
}
