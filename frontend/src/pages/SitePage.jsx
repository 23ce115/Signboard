import { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom'
import { api, fileUrl } from '../api.js'
import SiteDetailsForm from '../components/SiteDetailsForm.jsx'
import UploadPicker from '../components/UploadPicker.jsx'
import FileRow from '../components/FileRow.jsx'
import { ErrorAlert, Notice, Skeleton } from '../components/Status.jsx'
import { ROLES, ROLE_KEYS, isImageName } from '../uploads.js'
import { timeAgo } from '../ui.js'
import ConfirmStep from './ConfirmStep.jsx'
import Icon from '../components/Icon.jsx'
import Magnet from '../motion/Magnet.jsx'

const STEPS = [
  { key: 'sources', label: 'Sources' },
  { key: 'confirm', label: 'Confirm' },
  { key: 'edit', label: 'Edit', phase: 4, title: 'Live editor',
    text: 'Click any text on your real site to change it, drag sections into place and rewrite with AI.' },
  { key: 'publish', label: 'Publish', phase: 4, title: 'Go live',
    text: 'Publish to a public link that works on every phone, with tap-to-call and maps built in.' },
]

const STATUS_TEXT = { ok: 'Read', pending: 'Queued', failed: 'Blocked' }

function SiteSkeleton() {
  return (
    <div aria-busy="true">
      <Skeleton width="45%" height={56} className="mb-3" />
      <Skeleton width="30%" height={16} className="mb-5" />
      <Skeleton height={48} className="mb-5" />
      <Skeleton height={320} />
    </div>
  )
}

export default function SitePage() {
  const { id, step = 'sources' } = useParams()
  const location = useLocation()
  const navigate = useNavigate()
  const [site, setSite] = useState(null)
  const [error, setError] = useState(null)
  const [notice, setNotice] = useState(location.state?.notice || null)
  const [copied, setCopied] = useState(false)
  // Where the last step change came from, so the new step can open out from that tab.
  const [origin, setOrigin] = useState(null)
  const pageRef = useRef(null)

  const load = useCallback(() => {
    setError(null)
    return api.getSite(id).then(setSite).catch(setError)
  }, [id])
  useEffect(() => { load() }, [load])

  // While a build runs in the background, refresh every 1.5 seconds to show progress.
  const building = site?.content?.build?.state === 'running'
  useEffect(() => {
    if (!building) return undefined
    const t = setInterval(() => { api.getSite(id).then(setSite).catch(() => {}) }, 1500)
    return () => clearInterval(t)
  }, [building, id])

  if (error && !site) return <ErrorAlert error={error} onRetry={load} />
  if (!site) return <SiteSkeleton />

  const current = STEPS.find((s) => s.key === step)
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(window.location.origin + site.publicPath)
      setCopied(true)
      setTimeout(() => setCopied(false), 1600)
    } catch { /* clipboard blocked; ignore */ }
  }

  return (
    <div className="sb-page" ref={pageRef}>
      <header className="sb-site-head">
        <div className="sb-site-title">
          <h1 className="sb-display-l">{site.businessName}</h1>
          <span className={`sb-tag ${site.status === 'published' ? 'is-positive' : ''}`}>{site.status === 'published' ? 'Live' : 'Draft'}</span>
        </div>
        <dl className="sb-meta">
          <div><dt>City</dt><dd><Icon name="pin" size={16} />{site.city}</dd></div>
          <div>
            <dt>Public link</dt>
            <dd>
              <Icon name="link" size={16} />
              <span className="sb-mono">{site.publicPath}</span>
              <button type="button" className={`sb-copy ${copied ? 'is-done' : ''}`} onClick={copy}>
                <span className="sb-copy-icon"><Icon name={copied ? 'check' : 'copy'} size={14} /></span>
                <span aria-live="polite">{copied ? 'Copied' : 'Copy link'}</span>
              </button>
            </dd>
          </div>
          <div><dt>Updated</dt><dd><Icon name="refresh" size={16} />{timeAgo(site.updatedAt)}</dd></div>
        </dl>
      </header>

      {notice && (
        <Notice variant={notice.variant || 'info'} onClose={() => setNotice(null)}>
          {notice.text || notice}
        </Notice>
      )}

      <Stepper step={step} site={site} onPick={(key, e) => {
        const page = pageRef.current?.getBoundingClientRect()
        const r = e?.currentTarget?.getBoundingClientRect()
        if (page && r) setOrigin(Math.round(r.left + r.width / 2 - page.left))
        navigate(`/sites/${id}/${key}`)
      }} />

      <div key={step} className={origin === null ? 'sb-enter' : 'sb-wipe'} style={origin === null ? undefined : { '--ox': `${origin}px` }}>
      {step === 'sources' && (
        <>
          <SourcesStep site={site} onChanged={setSite} reload={load} />
          <div className="sb-step-foot">
            <Magnet padding={60} magnetStrength={3} maxOffset={10}>
              <button type="button" className="btn btn-sb" onClick={(e) => {
                const page = pageRef.current?.getBoundingClientRect()
                const nav = pageRef.current?.querySelector('.sb-stepper button:nth-child(2)')?.getBoundingClientRect()
                if (page && nav) setOrigin(Math.round(nav.left + nav.width / 2 - page.left))
                navigate(`/sites/${id}/confirm`)
                window.scrollTo({ top: 0 })
              }}>
                <span>Continue to build</span><Icon name="arrowRight" className="sb-nudge" />
              </button>
            </Magnet>
          </div>
        </>
      )}
      {step === 'confirm' && <ConfirmStep site={site} onChanged={setSite} reload={load} />}
      {current?.phase && <ComingSoon step={current} />}
      {!current && (
        <div className="sb-locked">
          <p className="sb-body">This step does not exist.</p>
          <Link to={`/sites/${id}`} className="btn btn-ghost">Back to sources</Link>
        </div>
      )}
      </div>
    </div>
  )
}

/** Tabs for the four steps, with one ink bar that slides to the current step. */
function Stepper({ step, onPick, site }) {
  const nav = useRef(null)
  const [bar, setBar] = useState(null)
  useLayoutEffect(() => {
    const measure = () => {
      const el = nav.current?.querySelector('[aria-current="step"]')
      if (el) setBar({ x: el.offsetLeft, y: el.offsetTop + el.offsetHeight - 3, w: el.offsetWidth })
    }
    measure()
    window.addEventListener('resize', measure)
    document.fonts?.ready.then(measure)
    return () => window.removeEventListener('resize', measure)
  }, [step, site.content?.build?.state])

  return (
    <nav className="sb-stepper" aria-label="Site steps" ref={nav}>
      {STEPS.map((s, i) => (
        <button key={s.key} type="button" className={s.key === step ? 'is-active' : ''}
          aria-current={s.key === step ? 'step' : undefined}
          onClick={(e) => onPick(s.key, e)}>
          <span className="sb-stepper-n">{i + 1}</span>
          <span>{s.label}</span>
          {s.phase && <span className="sb-stepper-note"><Icon name="lock" size={14} />Later</span>}
          {s.key === 'confirm' && stepBadge(site)}
        </button>
      ))}
      {bar && <span className="sb-stepper-bar" aria-hidden="true"
        style={{ transform: `translate(${bar.x}px, ${bar.y}px) scaleX(${bar.w})` }} />}
    </nav>
  )
}

function stepBadge(site) {
  const state = site.content?.build?.state
  const word = { running: 'Building', needs_input: 'Needs you', ready: 'Done', failed: 'Stopped' }[state]
  if (!word) return null
  const tone = { running: 'is-running', needs_input: 'is-caution', ready: 'is-positive', failed: 'is-critical' }[state]
  return <span className={`sb-stepper-state ${tone}`}>{word}</span>
}

function ComingSoon({ step }) {
  return (
    <section className="sb-locked" key={step.key}>
      <span className="sb-locked-icon"><Icon name="lock" size={22} /></span>
      <h2 className="sb-display-m">{step.title}</h2>
      <p className="sb-caption">Arrives in Phase {step.phase}.</p>
      <p className="sb-body">{step.text}</p>
    </section>
  )
}
function SourcesStep({ site, onChanged, reload }) {
  const [details, setDetails] = useState(() => ({
    businessName: site.businessName,
    city: site.city,
    links: (site.inputs?.links || []).join('\n'),
    notes: site.inputs?.notes || '',
  }))
  const [saving, setSaving] = useState(false)
  const [saveError, setSaveError] = useState(null)
  const [saved, setSaved] = useState(false)

  const save = async (e) => {
    e.preventDefault()
    setSaving(true)
    setSaveError(null)
    setSaved(false)
    try {
      const updated = await api.updateSite(site.id, details)
      onChanged(updated)
      setDetails((d) => ({ ...d, links: (updated.inputs?.links || []).join('\n') }))
      setSaved(true)
    } catch (err) {
      setSaveError(err)
    } finally {
      setSaving(false)
    }
  }

  const links = site.sources.filter((s) => s.type === 'link')
  const fileCount = site.sources.filter((s) => s.type === 'file').length

  return (
    <div className="row g-5">
      <div className="col-lg-6">
        <form onSubmit={save} noValidate className="sb-form-section sb-card">
          <div className="sb-section-head">
            <div><h2 className="sb-heading">About the business</h2><p className="sb-body-s sb-muted">Change anything and save. Links are read again on the next build.</p></div>
          </div>
          <ErrorAlert error={saveError} onClose={() => setSaveError(null)} />
          <SiteDetailsForm value={details} onChange={(d) => { setDetails(d); setSaved(false) }}
            fieldErrors={saveError?.fields} disabled={saving} />
          {links.length > 0 && (
            <ul className="sb-link-list">
              {links.map((l) => (
                <li key={l.id} className="sb-link-row">
                  <Icon name="globe" size={16} />
                  <span className="u">{l.label}</span>
                  <span className={`sb-tag is-${l.status}`}>{STATUS_TEXT[l.status]}</span>
                </li>
              ))}
            </ul>
          )}
          <div className="sb-actions mt-4">
            <button type="submit" className={`btn btn-ghost ${saving ? 'is-busy' : ''}`} disabled={saving}><Icon name="check" /><span>{saving ? 'Saving' : 'Save details'}</span></button>
            {saved && <span className="sb-state is-positive sb-pop" role="status"><Icon name="check" size={16} />Saved</span>}
          </div>
        </form>
      </div>

      <div className="col-lg-6">
        <section className="sb-form-section sb-card">
          <div className="sb-section-head">
            <div><h2 className="sb-heading">Files</h2><p className="sb-body-s sb-muted">{fileCount} {fileCount === 1 ? 'file' : 'files'}. Photos and PDFs are read with AI when you build.</p></div>
          </div>
          {ROLE_KEYS.map((role) => (
            <RoleFiles key={role} site={site} role={role} reload={reload} />
          ))}
        </section>
      </div>
    </div>
  )
}

function RoleFiles({ site, role, reload }) {
  const [picked, setPicked] = useState([])
  const [busy, setBusy] = useState(false)
  const [removing, setRemoving] = useState(null)
  const [error, setError] = useState(null)

  const existing = site.sources.filter((s) => s.type === 'file' && s.role === role)

  const upload = async () => {
    setBusy(true)
    setError(null)
    try {
      await api.uploadSources(site.id, role, picked)
      setPicked([])
      await reload()
    } catch (err) {
      setError(err)
    } finally {
      setBusy(false)
    }
  }

  const remove = async (src) => {
    setRemoving(src.id)
    setError(null)
    try {
      await api.deleteSource(site.id, src.id)
      await reload()
    } catch (err) {
      setError(err)
    } finally {
      setRemoving(null)
    }
  }

  const items = existing.map((s) => ({
    key: s.id,
    name: s.label,
    thumb: isImageName(s.label) ? fileUrl(s.fileUrl) : null,
    status: s.status,
    statusText: STATUS_TEXT[s.status],
    detail: s.caption || '',
    onRemove: () => remove(s),
    removing: removing === s.id,
  }))

  return (
    <div className="sb-role">
      <div className="sb-role-head">
        <h3 className="sb-label-head">{ROLES[role].label}</h3>
        <span className="sb-caption">{existing.length} {existing.length === 1 ? 'file' : 'files'}</span>
      </div>
      {existing.length > 0 && <div className="mb-3"><FileRow items={items} /></div>}
      <ErrorAlert error={error} onClose={() => setError(null)} />
      <UploadPicker role={role} title={existing.length ? 'Add more' : 'Add files'} compact value={picked} onChange={setPicked} disabled={busy} />
      {picked.length > 0 && (
        <button type="button" className="btn btn-ghost btn-sm mt-3" onClick={upload} disabled={busy}>
          <Icon name="upload" size={16} /><span>{busy ? 'Uploading' : `Upload ${picked.length} file${picked.length > 1 ? 's' : ''}`}</span>
        </button>
      )}
    </div>
  )
}
