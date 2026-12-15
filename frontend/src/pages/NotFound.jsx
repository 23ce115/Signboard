import { Link } from 'react-router-dom'

export default function NotFound() {
  return (
    <section className="sb-locked sb-page">
      <h1 className="sb-display-l">Wrong turn</h1>
      <p className="sb-standfirst">This page does not exist. Check the address, or start from your sites.</p>
      <Link to="/" className="btn btn-sb">Go to your sites</Link>
    </section>
  )
}
