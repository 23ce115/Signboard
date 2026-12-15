import { useEffect, useRef, useState } from 'react'
import { Routes, Route, Link, NavLink, Outlet, useLocation } from 'react-router-dom'
import { Container, Nav, Navbar } from 'react-bootstrap'
import HomePage from './pages/HomePage.jsx'
import CreatePage from './pages/CreatePage.jsx'
import SitePage from './pages/SitePage.jsx'
import EditorPage from './pages/EditorPage.jsx'
import PublicSitePage from './pages/PublicSitePage.jsx'
import PreviewPage from './pages/PreviewPage.jsx'
import NotFound from './pages/NotFound.jsx'
import Wordmark from './components/Wordmark.jsx'
import Icon from './components/Icon.jsx'
import { prefersReducedMotion } from './ui.js'
import { useReveals } from './motion/reveal.js'

function currentTheme() {
  const set = document.documentElement.dataset.theme
  if (set === 'light' || set === 'dark') return set
  return window.matchMedia?.('(prefers-color-scheme: dark)').matches ? 'dark' : 'light'
}

/** Switches between the light and dark themes and remembers the choice.
 *  Where the browser supports view transitions, the new theme opens as a circle from the switch. */
function ThemeSwitch() {
  const [theme, setTheme] = useState(currentTheme)
  const next = theme === 'dark' ? 'light' : 'dark'

  const apply = () => {
    document.documentElement.dataset.theme = next
    try { localStorage.setItem('sb-theme', next) } catch { /* storage blocked; the switch still works for this visit */ }
    setTheme(next)
  }

  const flip = (e) => {
    if (!document.startViewTransition || prefersReducedMotion()) { apply(); return }
    const r = e.currentTarget.getBoundingClientRect()
    const x = r.left + r.width / 2
    const y = r.top + r.height / 2
    const radius = Math.hypot(Math.max(x, window.innerWidth - x), Math.max(y, window.innerHeight - y))
    const t = document.startViewTransition(apply)
    t.ready.then(() => {
      document.documentElement.animate(
        { clipPath: [`circle(0px at ${x}px ${y}px)`, `circle(${radius}px at ${x}px ${y}px)`] },
        { duration: 520, easing: 'cubic-bezier(0.16, 1, 0.3, 1)', pseudoElement: '::view-transition-new(root)' },
      )
    }).catch(() => {})
  }

  return (
    <button type="button" className="sb-theme-switch" onClick={flip} aria-label={`Use the ${next} theme`}>
      <span className="sb-theme-icon" key={theme}><Icon name={theme === 'dark' ? 'moon' : 'sun'} size={18} /></span>
      <span>{next === 'dark' ? 'Dark' : 'Light'}</span>
    </button>
  )
}

function BuilderLayout() {
  const { pathname } = useLocation()
  useEffect(() => { window.scrollTo(0, 0) }, [pathname])
  const mainRef = useRef(null)
  useReveals(mainRef)

  return (
    <>
      <Navbar expand="md" className="sb-nav" collapseOnSelect>
        <Container>
          <Navbar.Brand as={Link} to="/" className="sb-brand"><Wordmark /></Navbar.Brand>
          <Navbar.Toggle aria-controls="main-nav" className="sb-nav-toggle">Menu</Navbar.Toggle>
          <Navbar.Collapse id="main-nav">
            <Nav className="ms-auto align-items-md-center">
              <Nav.Link as={NavLink} to="/" end eventKey="home">Your sites</Nav.Link>
              <Nav.Link as={NavLink} to="/new" eventKey="new">Create a site</Nav.Link>
              <ThemeSwitch />
            </Nav>
          </Navbar.Collapse>
        </Container>
      </Navbar>
      <main className="sb-main" ref={mainRef}>
        <Container key={pathname.split('/').slice(0, 3).join('/')} className="sb-enter">
          <Outlet />
        </Container>
      </main>
      <footer className="sb-footer">
        <Container className="sb-footer-row">
          <Wordmark className="sm" />
          <span>Facts on your site come from your sources. We never invent them.</span>
        </Container>
      </footer>
    </>
  )
}

export default function App() {
  return (
    <Routes>
      {/* Public pages have no builder chrome. */}
      <Route path="/s/:slug" element={<PublicSitePage />} />
      <Route path="/sites/:id/preview" element={<PreviewPage />} />
      {/* The editor is the real page, full width, under its own bar. */}
      <Route path="/sites/:id/editor" element={<EditorPage />} />

      <Route element={<BuilderLayout />}>
        <Route index element={<HomePage />} />
        <Route path="/new" element={<CreatePage />} />
        <Route path="/sites/:id" element={<SitePage />} />
        <Route path="/sites/:id/:step" element={<SitePage />} />
        <Route path="*" element={<NotFound />} />
      </Route>
    </Routes>
  )
}
