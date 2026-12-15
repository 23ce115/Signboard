import { useParams } from 'react-router-dom'
import Wordmark from '../components/Wordmark.jsx'

// Phase 3 renders the real published site here, with the business's own design.
export default function PublicSitePage() {
  const { slug } = useParams()
  return (
    <main className="sb-public-wait">
      <Wordmark />
      <p className="sb-body">The public page for <span className="sb-mono">{slug}</span> arrives in Phase 3.</p>
    </main>
  )
}
