import { Link, useParams } from 'react-router-dom'

export default function EditorPage() {
  const { id } = useParams()
  return (
    <section className="sb-locked sb-page">
      <h1 className="sb-display-l">Live editor</h1>
      <p className="sb-caption">Arrives in Phase 4.</p>
      <p className="sb-body">In-place editing, drag-to-reorder and AI rewrites.</p>
      <Link to={`/sites/${id}`} className="btn btn-ghost">Back to the site</Link>
    </section>
  )
}
