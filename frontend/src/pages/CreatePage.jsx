import { useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Form } from 'react-bootstrap'
import { api } from '../api.js'
import { BasicsFields, ExtrasFields } from '../components/SiteDetailsForm.jsx'
import UploadPicker from '../components/UploadPicker.jsx'
import { ErrorAlert } from '../components/Status.jsx'
import { ROLES, ROLE_KEYS } from '../uploads.js'
import { previewSlug } from '../ui.js'
import Magnet from '../motion/Magnet.jsx'
import Icon from '../components/Icon.jsx'
import SignPlate from '../components/SignPlate.jsx'

const EMPTY = { businessName: '', city: '', links: '', notes: '' }

function Section({ n, title, sub, children }) {
  return (
    <section className="sb-form-section sb-card sb-reveal-up">
      <div className="sb-section-head">
        <span className="sb-section-n">{n}</span>
        <div><h2 className="sb-heading">{title}</h2><p className="sb-body-s sb-muted">{sub}</p></div>
      </div>
      {children}
    </section>
  )
}

export default function CreatePage() {
  const navigate = useNavigate()
  const [details, setDetails] = useState(EMPTY)
  const [files, setFiles] = useState({ menu: [], gallery: [], team: [] })
  const [busy, setBusy] = useState(null) // { label, step, total }
  const [error, setError] = useState(null)

  const linkCount = details.links.split('\n').filter((l) => l.trim()).length
  const checks = useMemo(() => [
    { key: 'name', label: 'Business name', on: !!details.businessName.trim(), weight: 25 },
    { key: 'city', label: 'City', on: !!details.city.trim(), weight: 20 },
    { key: 'links', label: 'Links', on: linkCount > 0, n: linkCount, weight: 15 },
    { key: 'notes', label: 'Notes', on: details.notes.trim().length > 20, weight: 15 },
    ...ROLE_KEYS.map((r) => ({ key: r, label: ROLES[r].label, on: files[r].length > 0, n: files[r].length, weight: r === 'team' ? 5 : 10 })),
  ], [details, files, linkCount])
  const score = checks.reduce((s, c) => s + (c.on ? c.weight : 0), 0)
  const strength = score >= 85 ? 'Excellent' : score >= 60 ? 'Strong' : score >= 45 ? 'Good start' : 'Getting started'

  const uploadsToDo = ROLE_KEYS.filter((r) => files[r].length)
  const totalSteps = 1 + uploadsToDo.length

  const submit = async (e) => {
    e.preventDefault()
    setError(null)
    let site
    try {
      setBusy({ label: 'Creating your site', step: 1, total: totalSteps })
      site = await api.createSite(details)
    } catch (err) {
      setError(err)
      setBusy(null)
      window.scrollTo({ top: 0 })
      return
    }
    // The site exists now. Upload files role by role; if one fails, continue on the Sources step.
    for (let i = 0; i < uploadsToDo.length; i++) {
      const role = uploadsToDo[i]
      try {
        setBusy({ label: `Uploading ${ROLES[role].label.toLowerCase()}`, step: i + 2, total: totalSteps })
        await api.uploadSources(site.id, role, files[role])
      } catch (err) {
        navigate(`/sites/${site.id}/sources`, {
          state: { notice: { variant: 'warning', text: `Your site was created, but the ${ROLES[role].label.toLowerCase()} upload failed: ${err.message}` } },
        })
        return
      }
    }
    navigate(`/sites/${site.id}/sources`, { state: { notice: { variant: 'success', text: 'Site created. Here is everything Signboard has to work with.' } } })
  }

  const disabled = !!busy
  return (
    <Form onSubmit={submit} noValidate className="sb-page">
      <header className="sb-page-head">
        <h1 className="sb-display-l">Tell us about your business</h1>
        <p className="sb-standfirst">Only the name and city are required. The more you add, the better your site.</p>
      </header>

      <ErrorAlert error={error} onClose={() => setError(null)} />

      <div className="row g-5">
        <div className="col-lg-7">
          <Section n="1" title="The basics" sub="Who you are and where to find you.">
            <BasicsFields value={details} onChange={setDetails} fieldErrors={error?.fields} disabled={disabled} />
          </Section>

          <Section n="2" title="Links and notes" sub="Your website, socials, maps listing and anything you want customers to know.">
            <ExtrasFields value={details} onChange={setDetails} fieldErrors={error?.fields} disabled={disabled} />
          </Section>

          <Section n="3" title="Files" sub="Menus and price lists are copied exactly. Photos are ranked for your hero and gallery.">
            <div className="d-grid gap-4">
              {ROLE_KEYS.map((role) => (
                <UploadPicker key={role} role={role} value={files[role]} disabled={disabled}
                  onChange={(list) => setFiles((f) => ({ ...f, [role]: list }))} />
              ))}
            </div>
          </Section>
        </div>

        <div className="col-lg-5">
          <aside className="sb-sticky">
            <figure className="sb-sign">
              <figcaption className="sb-caption">Your sign, as it stands</figcaption>
              <SignPlate size="md" blank={!details.businessName.trim()}
                name={details.businessName.trim() || 'Your business'}
                city={details.city.trim() || 'Your city'} />
              <div className="sb-sign-url"><Icon name="link" size={16} /><span>/s/{previewSlug(details.businessName, details.city)}</span></div>
            </figure>

            <div className="sb-panel sb-card">
              <div className="sb-panel-head">
                <h2 className="sb-label-head">Source strength</h2>
                <span className="sb-caption">{strength}</span>
              </div>
              <div className="sb-meter" role="progressbar" aria-label="Source strength" aria-valuemin={0} aria-valuemax={100} aria-valuenow={score}>
                <span style={{ transform: `scaleX(${Math.max(score, 3) / 100})` }} />
              </div>
              <ul className="sb-checks">
                {checks.map((c) => (
                  <li key={c.key} className={c.on ? 'is-on' : ''}>
                    <span className="sb-check-label"><span className="sb-tick" aria-hidden="true"><Icon name="check" size={14} /></span>{c.label}</span>
                    <span className="sb-check-state">{c.on ? (c.n > 0 ? `${c.n} added` : 'Added') : 'Not yet'}</span>
                  </li>
                ))}
              </ul>
            </div>

            {busy ? (
              <div className="sb-panel sb-card" role="status">
                <p className="sb-label-head">{busy.label}</p>
                <div className="sb-meter is-live"><span style={{ transform: `scaleX(${busy.step / busy.total})` }} /></div>
                <p className="sb-caption">Step {busy.step} of {busy.total}</p>
              </div>
            ) : (
              <Magnet padding={50} magnetStrength={4} maxOffset={8} style={{ display: 'block' }}>
                <button type="submit" className="btn btn-sb btn-lg w-100" disabled={disabled}><Icon name="brush" /><span>Create site</span></button>
              </Magnet>
            )}
            <p className="sb-body-s"><mark className="sb-mark">Nothing is published until you say so.</mark></p>
          </aside>
        </div>
      </div>
    </Form>
  )
}
