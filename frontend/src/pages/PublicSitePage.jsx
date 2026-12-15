import { useEffect, useState } from 'react'
import { useParams } from 'react-router-dom'
import { api } from '../api.js'
import PublicSite from '../site/PublicSite.jsx'
import Wordmark from '../components/Wordmark.jsx'

/** A published site at /s/:slug, readable without logging in. */
export default function PublicSitePage() {
  const { slug } = useParams()
  const [site, setSite] = useState(null)
  const [error, setError] = useState(null)

  const load = () => {
    setError(null)
    api.publicSite(slug).then(setSite).catch(setError)
  }
  useEffect(load, [slug])

  useEffect(() => {
    if (!site) return
    document.title = `${site.businessName}, ${site.city}`
    const desc = site.content?.copy?.heroSubheadline
    let meta = document.querySelector('meta[name="description"]')
    if (meta && desc) meta.setAttribute('content', desc)
  }, [site])

  if (error) {
    const missing = error.status === 404
    return (
      <main className="sb-public-wait">
        <Wordmark />
        <h1 className="sb-display-m">{missing ? 'This site is not published' : 'This site could not load'}</h1>
        <p className="sb-body">
          {missing ? 'The address may be mistyped, or the owner has taken the site offline.' : error.message}
        </p>
        {!missing && <button type="button" className="btn btn-ghost" onClick={load}>Try again</button>}
      </main>
    )
  }
  if (!site) return <main className="sb-public-wait" aria-busy="true"><Wordmark /></main>
  return <PublicSite page site={site} />
}
