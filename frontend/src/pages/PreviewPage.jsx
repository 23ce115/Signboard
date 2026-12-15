import { useEffect, useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router-dom'
import { api } from '../api.js'
import PublicSite from '../site/PublicSite.jsx'
import { LOOKS, LOOK_IDS } from '../site/looks.js'
import Icon from '../components/Icon.jsx'

/**
 * The owner's preview: the real public page under a thin builder bar. Trying another look only changes this
 * view; Redesign with AI asks Gemini for a new design and saves it. Publish puts the page at its public link.
 */
export default function PreviewPage() {
  const { id } = useParams()
  const [site, setSite] = useState(null)
  const [status, setStatus] = useState(null)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(null)
  const [params] = useSearchParams()
  // The look drum on the Confirm step links here with ?look= to open the preview in that look.
  const [tryLook, setTryLook] = useState(() => (LOOK_IDS.includes(params.get('look')) ? params.get('look') : ''))

  const load = () => {
    setError(null)
    Promise.all([api.preview(id), api.getSite(id)])
      .then(([p, s]) => { setSite(p); setStatus(s.status) })
      .catch(setError)
  }
  useEffect(load, [id])
  useEffect(() => { if (site) document.title = `Preview: ${site.businessName}` }, [site])

  const act = async (kind) => {
    setBusy(kind)
    setError(null)
    try {
      if (kind === 'redesign') {
        await api.redesign(id)
        setTryLook('')
        setSite(await api.preview(id))
      } else {
        const s = kind === 'publish' ? await api.publish(id) : await api.unpublish(id)
        setStatus(s.status)
      }
    } catch (e) {
      setError(e)
    } finally {
      setBusy(null)
    }
  }

  const design = site?.content?.design
  const current = tryLook || design?.look
  const live = status === 'published'

  return (
    <div className="sb-preview-page">
      <div className="sb-preview-bar" role="region" aria-label="Preview controls">
        <Link to={`/sites/${id}/confirm`} className="sb-preview-back"><Icon name="arrowLeft" size={16} />Builder</Link>
        {site && (
          <>
            <label className="sb-preview-look">
              <span>Look</span>
              <select value={current || ''} onChange={(e) => setTryLook(e.target.value === design?.look ? '' : e.target.value)}>
                {LOOK_IDS.map((l) => (
                  <option key={l} value={l}>{LOOKS[l].label}{l === design?.look ? ' (chosen)' : ''}</option>
                ))}
              </select>
            </label>
            {tryLook && <span className="sb-preview-note">Trying a look. Only you see this.</span>}
            <div className="sb-preview-actions">
              <Link to={`/sites/${id}/editor`} className="btn btn-ghost btn-sm"><Icon name="pencil" size={16} /><span>Edit</span></Link>
              <button type="button" className="btn btn-ghost btn-sm" disabled={!!busy} onClick={() => act('redesign')}>
                {busy === 'redesign' ? 'Redesigning…' : 'Redesign with AI'}
              </button>
              {live && <a className="btn btn-ghost btn-sm" href={`/s/${site.slug}`} target="_blank" rel="noreferrer">Open public page</a>}
              <button type="button" className={`btn btn-sm ${live ? 'btn-ghost' : 'btn-sb'}`} disabled={!!busy}
                onClick={() => act(live ? 'unpublish' : 'publish')}>
                {busy === 'publish' ? 'Publishing…' : busy === 'unpublish' ? 'Taking offline…' : live ? 'Take offline' : 'Publish'}
              </button>
            </div>
          </>
        )}
      </div>
      {error && (
        <div className="sb-preview-error" role="alert">
          {error.message}
          {!site && <button type="button" className="btn btn-ghost btn-sm" onClick={load}>Try again</button>}
        </div>
      )}
      {site ? <PublicSite page site={site} designOverride={tryLook ? { look: tryLook, accent: undefined, fonts: undefined } : null} />
        : !error && <p className="sb-preview-loading" aria-busy="true">Loading the preview…</p>}
    </div>
  )
}
