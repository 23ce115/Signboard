import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api } from '../api.js'
import PublicSite from '../site/PublicSite.jsx'
import Icon from '../components/Icon.jsx'
import Magnet from '../motion/Magnet.jsx'
import { ErrorAlert, Skeleton } from '../components/Status.jsx'
import { warp } from '../motion/hyperspace.js'
import { timeAgo } from '../ui.js'

// Steps 3 and 4 of a site: Edit (the door into the live editor) and Publish.

const isBuilt = (site) => !!site.content?.copy

function NotBuilt({ id, what }) {
  return (
    <section className="sb-locked">
      <span className="sb-locked-icon"><Icon name="lock" size={22} /></span>
      <h2 className="sb-display-m">Build the site first</h2>
      <p className="sb-body">{what}</p>
      <Link to={`/sites/${id}/confirm`} className="btn btn-sb"><span>Go to the build step</span><Icon name="arrowRight" className="sb-nudge" /></Link>
    </section>
  )
}

/** A thumbnail that opens somewhere on click. Not a link, because the page inside it has links of its own;
 *  the buttons beside it are the keyboard way in. */
function ThumbDoor({ to, external, children }) {
  const navigate = useNavigate()
  const open = () => (external ? window.open(to, '_blank', 'noreferrer') : navigate(to))
  return <div className="sb-thumb-link" onClick={open} role="presentation">{children}</div>
}

/** The real page, small, scrolling slowly under the pointer. Decorative: the editor is where it is used. */
function PageThumb({ siteId, version }) {
  const [view, setView] = useState(null)
  const [failed, setFailed] = useState(false)
  useEffect(() => {
    let live = true
    api.preview(siteId).then((p) => live && setView(p)).catch(() => live && setFailed(true))
    return () => { live = false }
  }, [siteId, version])
  if (failed) return null
  return (
    <div className="sb-thumb" aria-hidden="true">
      <div className="sb-thumb-chrome"><span /><span /><span /></div>
      <div className="sb-thumb-window">
        {view ? <div className="sb-thumb-page" inert=""><PublicSite site={view} /></div> : <Skeleton height="100%" />}
      </div>
    </div>
  )
}

export function EditStep({ site }) {
  if (!isBuilt(site)) return <NotBuilt id={site.id} what="The editor works on the finished page, so it opens once the build is done." />
  return (
    <div className="sb-finish">
      <div className="sb-finish-text">
        <h2 className="sb-display-m">Edit on the real page</h2>
        <p className="sb-standfirst">What you see is what visitors get. Change it where it stands.</p>
        <ul className="sb-finish-list">
          <li><Icon name="pencil" size={18} /><span>Click any heading, line or contact detail and type.</span></li>
          <li><Icon name="grip" size={18} /><span>Drag sections into the order you want.</span></li>
          <li><Icon name="sparkle" size={18} /><span>Ask the AI to rewrite one section. The rest stays as it is.</span></li>
          <li><Icon name="undo" size={18} /><span>Undo, redo, or reload the saved page at any time.</span></li>
        </ul>
        <p className="sb-body-s sb-muted">The AI only writes wording. Phone numbers, addresses, hours and prices change only when you type them.</p>
        <div className="sb-actions mt-4">
          <Magnet padding={60} magnetStrength={3} maxOffset={10}>
            <Link to={`/sites/${site.id}/editor`} className="btn btn-sb"><Icon name="pencil" /><span>Open the editor</span><Icon name="arrowRight" className="sb-nudge" /></Link>
          </Magnet>
          <Link to={`/sites/${site.id}/preview`} className="btn btn-ghost"><Icon name="eye" /><span>Preview</span></Link>
        </div>
      </div>
      <ThumbDoor to={`/sites/${site.id}/editor`}>
        <PageThumb siteId={site.id} version={site.updatedAt} />
      </ThumbDoor>
    </div>
  )
}

export function PublishStep({ site, onChanged }) {
  const [busy, setBusy] = useState(null)
  const [error, setError] = useState(null)
  const [copied, setCopied] = useState(false)
  const button = useRef(null)
  if (!isBuilt(site)) return <NotBuilt id={site.id} what="A page can go live once it has been built." />

  const live = site.status === 'published'
  const url = window.location.origin + site.publicPath

  const act = async (publish) => {
    setBusy(publish ? 'publish' : 'unpublish')
    setError(null)
    try {
      const s = publish ? await api.publish(site.id) : await api.unpublish(site.id)
      if (publish) {
        const r = button.current?.getBoundingClientRect()
        await warp(r ? { x: r.left + r.width / 2, y: r.top + r.height / 2 } : {})
      }
      onChanged(s)
    } catch (e) {
      setError(e)
    } finally {
      setBusy(null)
    }
  }
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(url)
      setCopied(true)
      setTimeout(() => setCopied(false), 1600)
    } catch { /* clipboard blocked; the link is on screen */ }
  }

  return (
    <div className="sb-finish">
      <div className="sb-finish-text">
        <span className={`sb-tag ${live ? 'is-positive' : ''}`}>{live ? 'Live' : 'Draft'}</span>
        <h2 className="sb-display-m">{live ? 'Your page is live' : 'Ready when you are'}</h2>
        <p className="sb-standfirst">
          {live ? 'Anyone with the link can open it, on any phone. Edits you save show up straight away.'
            : 'Publishing puts the page at its public link. You can take it offline again at any time.'}
        </p>
        <div className="sb-publink">
          <Icon name="link" size={18} />
          <span className="sb-mono">{url}</span>
          <button type="button" className={`sb-copy ${copied ? 'is-done' : ''}`} onClick={copy}>
            <span className="sb-copy-icon"><Icon name={copied ? 'check' : 'copy'} size={14} /></span>
            <span aria-live="polite">{copied ? 'Copied' : 'Copy link'}</span>
          </button>
        </div>
        <ErrorAlert error={error} onClose={() => setError(null)} />
        <div className="sb-actions mt-4">
          {live ? (
            <>
              <a href={site.publicPath} target="_blank" rel="noreferrer" className="btn btn-sb"><Icon name="globe" /><span>Open the live page</span></a>
              <Link to={`/sites/${site.id}/editor`} className="btn btn-ghost"><Icon name="pencil" /><span>Edit</span></Link>
              <button type="button" className={`btn btn-ghost ${busy ? 'is-busy' : ''}`} disabled={!!busy} onClick={() => act(false)}>
                <Icon name="x" /><span>{busy === 'unpublish' ? 'Taking offline…' : 'Take offline'}</span>
              </button>
            </>
          ) : (
            <>
              <Magnet padding={60} magnetStrength={3} maxOffset={10}>
                <button type="button" ref={button} className={`btn btn-sb ${busy ? 'is-busy' : ''}`} disabled={!!busy} onClick={() => act(true)}>
                  <Icon name="globe" /><span>{busy === 'publish' ? 'Publishing…' : 'Publish'}</span>
                </button>
              </Magnet>
              <Link to={`/sites/${site.id}/editor`} className="btn btn-ghost"><Icon name="pencil" /><span>Edit first</span></Link>
            </>
          )}
        </div>
        <p className="sb-caption mt-3">Last saved {timeAgo(site.updatedAt)}.</p>
      </div>
      <ThumbDoor to={live ? site.publicPath : `/sites/${site.id}/preview`} external={live}>
        <PageThumb siteId={site.id} version={site.updatedAt} />
      </ThumbDoor>
    </div>
  )
}
