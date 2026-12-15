import { useEffect, useId, useMemo, useState } from 'react'
import { Text, useEdit } from './edit.jsx'
import { FONTS, loadFonts, safeDesign } from './looks.js'
import { fileUrl } from '../api.js'
import './site.css'

// Renders a business's public page from its content and design. Used by /s/:slug and the owner's preview.
// Every section hides itself when it has nothing real to show. Inside the live editor (an EditContext) the
// same page becomes editable in place: see edit.jsx and pages/EditorPage.jsx.

const digits = (s) => (s || '').replace(/[^\d+]/g, '')
const mapsLink = (facts, name, city) => facts.mapsUrl
  || (facts.address ? `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(`${name}, ${facts.address}`)}`
    : null)
const webLink = (w) => (!w ? null : /^https?:\/\//i.test(w) ? w : `https://${w}`)
const paragraphs = (t) => (t || '').split(/\n+/).map((p) => p.trim()).filter(Boolean)
const hourLines = (h) => (h || '').split(/\s*[;\n]\s*/).map((x) => x.trim()).filter(Boolean)

function Action({ href, children, primary, external }) {
  if (!href) return null
  return (
    <a className={`ps-btn ${primary ? 'is-primary' : ''}`} href={href}
      {...(external ? { target: '_blank', rel: 'noreferrer' } : {})}>
      {children}
    </a>
  )
}

/** The page's one job: call, get directions, or write. The nav and the hero share it. */
function primaryAction(facts, name, city) {
  if (facts.phone) return { href: `tel:${digits(facts.phone)}`, label: `Call ${facts.phone}`, short: 'Call' }
  const maps = mapsLink(facts, name, city)
  if (maps) return { href: maps, label: 'Get directions', short: 'Directions', external: true }
  if (facts.email) return { href: `mailto:${facts.email}`, label: 'Email us', short: 'Email' }
  return null
}

function Photo({ photo, className = '', eager = false, ratio }) {
  if (!photo) return null
  return (
    <figure className={`ps-photo ${className}`} style={ratio ? { aspectRatio: ratio } : undefined}>
      <img src={fileUrl(photo.url)} alt={photo.caption || ''} loading={eager ? 'eager' : 'lazy'}
        decoding="async" {...(eager ? { fetchpriority: 'high' } : {})} />
      {photo.caption && !eager && <figcaption>{photo.caption}</figcaption>}
    </figure>
  )
}

function Nav({ name, links, action }) {
  return (
    <header className="ps-nav">
      <div className="ps-wrap ps-nav-row">
        <a className="ps-wordmark" href="#top">{name}</a>
        <nav aria-label="Sections" className="ps-nav-links">
          {links.map((l) => <a key={l.href} href={l.href}>{l.label}</a>)}
        </nav>
        {action && <Action href={action.href} primary external={action.external}>{action.short}</Action>}
      </div>
    </header>
  )
}

function FactsPlate({ facts, name, city }) {
  const maps = mapsLink(facts, name, city)
  const hours = hourLines(facts.hours)
  const items = [
    facts.address && { k: 'Address', v: <a href={maps} target="_blank" rel="noreferrer">{facts.address}</a> },
    hours.length > 0 && { k: 'Hours', v: hours.map((h) => <span key={h} className="ps-line">{h}</span>) },
    facts.phone && { k: 'Phone', v: <a href={`tel:${digits(facts.phone)}`}>{facts.phone}</a> },
  ].filter(Boolean)
  if (!items.length) return null
  return (
    <dl className="ps-plate">
      {items.map((i) => <div key={i.k}><dt>{i.k}</dt><dd>{i.v}</dd></div>)}
    </dl>
  )
}

function Hero({ style, copy, name, city, facts, cover, action, secondary }) {
  const actions = (action || secondary) && (
    <div className="ps-actions">
      {action && <Action href={action.href} primary external={action.external}>{action.label}</Action>}
      {secondary && <Action href={secondary.href}>{secondary.label}</Action>}
    </div>
  )
  const head = (
    <>
      <Text as="h1" className="ps-hero-title ps-rise" field="heroHeadline" value={copy.heroHeadline || name}
        placeholder="Headline" label="Headline" />
      <Text as="p" className="ps-hero-sub ps-rise" field="heroSubheadline" value={copy.heroSubheadline}
        placeholder="Add a line under the headline" label="Line under the headline" />
      {actions && <div className="ps-rise">{actions}</div>}
    </>
  )

  if (style === 'overlay' && cover) {
    return (
      <section className="ps-hero is-overlay" aria-label="Introduction">
        <Photo photo={cover} eager className="ps-hero-img" />
        <div className="ps-scrim" aria-hidden="true" />
        <div className="ps-wrap ps-hero-copy">{head}</div>
      </section>
    )
  }
  if (style === 'split' && cover) {
    return (
      <section className="ps-hero is-split" aria-label="Introduction">
        <div className="ps-wrap ps-split">
          <div className="ps-hero-copy">
            {head}
            <p className="ps-hero-where ps-rise">{facts.address || city}</p>
          </div>
          <Photo photo={cover} eager className="ps-hero-img" />
        </div>
      </section>
    )
  }
  return (
    <section className="ps-hero is-center" aria-label="Introduction">
      <div className="ps-wrap">
        <div className="ps-hero-copy">{head}</div>
        <FactsPlate facts={facts} name={name} city={city} />
      </div>
    </section>
  )
}

function About({ copy, photo }) {
  const edit = useEdit()
  const paras = paragraphs(copy.aboutText)
  if (!paras.length && !edit) return null
  return (
    <section id="about" className={`ps-section ps-about ${photo ? 'has-photo' : ''}`}>
      <div className="ps-wrap ps-about-grid">
        <div className="ps-about-text">
          <Text as="h2" className="ps-h2" field="aboutHeading" value={copy.aboutHeading || 'About us'} label="About heading" />
          {edit
            ? <Text as="div" multiline className="ps-about-edit" field="aboutText" value={copy.aboutText}
                placeholder="Say what you do and for whom. Press Enter for a new paragraph." label="About text" />
            : paras.map((p, i) => <p key={i} className={i === 0 ? 'ps-lead' : ''}>{p}</p>)}
        </div>
        {photo && <Photo photo={photo} ratio="4 / 5" />}
      </div>
    </section>
  )
}

function MenuRows({ items }) {
  return (
    <ul className="ps-rows">
      {items.map((it, i) => (
        <li key={`${it.name}-${i}`} className="ps-row">
          <div className="ps-row-main">
            <span className="ps-row-name">{it.name}</span>
            {it.description && <span className="ps-row-desc">{it.description}</span>}
          </div>
          {it.price && <span className="ps-row-price">{it.price}</span>}
        </li>
      ))}
    </ul>
  )
}

function Menu({ title, sections }) {
  const [tab, setTab] = useState(0)
  const uid = useId()
  const list = (sections || []).filter((s) => s.items?.length)
  if (!list.length) return null
  const total = list.reduce((n, s) => n + s.items.length, 0)
  const tabs = list.length >= 3 && total > 14

  return (
    <section id="menu" className="ps-section ps-menu">
      <div className="ps-wrap">
        <Text as="h2" className="ps-h2" field="menuTitle" value={title || 'Menu'} label="Menu title" />
        {tabs ? (
          <>
            <div className="ps-tabs" role="tablist" aria-label={title || 'Menu'}>
              {list.map((s, i) => (
                <button key={s.title} type="button" role="tab" id={`${uid}-t${i}`} aria-controls={`${uid}-p${i}`}
                  aria-selected={tab === i} tabIndex={tab === i ? 0 : -1} className="ps-tab"
                  onClick={() => setTab(i)}
                  onKeyDown={(e) => {
                    const d = e.key === 'ArrowRight' ? 1 : e.key === 'ArrowLeft' ? -1 : 0
                    if (!d) return
                    const n = (tab + d + list.length) % list.length
                    setTab(n)
                    document.getElementById(`${uid}-t${n}`)?.focus()
                  }}>
                  {s.title}
                </button>
              ))}
            </div>
            {list.map((s, i) => (
              <div key={s.title} role="tabpanel" id={`${uid}-p${i}`} aria-labelledby={`${uid}-t${i}`} hidden={tab !== i}
                className="ps-menu-panel">
                <MenuRows items={s.items} />
              </div>
            ))}
          </>
        ) : (
          <div className={`ps-menu-cols ${list.length > 1 ? 'is-two' : ''}`}>
            {list.map((s) => (
              <div key={s.title} className="ps-menu-group">
                {list.length > 1 && <h3 className="ps-h3">{s.title}</h3>}
                <MenuRows items={s.items} />
              </div>
            ))}
          </div>
        )}
      </div>
    </section>
  )
}

function Gallery({ heading, photos, layout }) {
  if (!photos.length) return null
  return (
    <section id="gallery" className="ps-section ps-gallery">
      <div className="ps-wrap">
        <Text as="h2" className="ps-h2" field="galleryHeading" value={heading || 'Gallery'} label="Gallery heading" />
      </div>
      <div className={`ps-wrap ps-gallery-${layout}`}
        style={layout === 'grid' ? { '--ps-cols': photos.length % 3 === 0 || photos.length === 1 ? 3 : photos.length % 2 === 0 ? 2 : 3 } : undefined}
        {...(layout === 'strip' ? { tabIndex: 0, role: 'region', 'aria-label': heading || 'Gallery' } : {})}>
        {photos.map((p) => <Photo key={p.id} photo={p} />)}
      </div>
    </section>
  )
}

function Team({ heading, photos }) {
  if (!photos.length) return null
  return (
    <section id="team" className="ps-section ps-team">
      <div className="ps-wrap">
        <Text as="h2" className="ps-h2" field="teamHeading" value={heading || 'Our team'} label="Team heading" />
        <div className="ps-team-grid">
          {photos.map((p) => <Photo key={p.id} photo={p} ratio="3 / 4" />)}
        </div>
      </div>
    </section>
  )
}

/** The contact details as plain fields the owner can type into. Only what the owner types is kept. */
function ContactFields({ facts }) {
  const rows = [
    ['address', 'Address', 'Add your address', false],
    ['hours', 'Opening hours', 'Add your hours, one line per day or range', true],
    ['phone', 'Phone', 'Add a phone number', false],
    ['email', 'Email', 'Add an email address', false],
    ['website', 'Website', 'Add a website', false],
  ]
  return (
    <div className="ps-contact-grid">
      {rows.map(([field, label, placeholder, multiline]) => (
        <div key={field} className={`ps-contact-item ${field === 'address' ? 'is-address' : ''}`}>
          <h3 className="ps-label">{label}</h3>
          <Text as="p" kind="fact" className="ps-big" field={field} multiline={multiline}
            value={field === 'hours' ? hourLines(facts.hours).join('\n') : facts[field]}
            placeholder={placeholder} label={label} />
        </div>
      ))}
    </div>
  )
}

function Contact({ heading, facts, name, city }) {
  const edit = useEdit()
  const maps = mapsLink(facts, name, city)
  const hours = hourLines(facts.hours)
  const web = webLink(facts.website)
  const has = facts.address || hours.length || facts.phone || facts.email || web || facts.socials?.length
  if (!has && !edit) return null
  return (
    <section id="contact" className="ps-section ps-contact">
      <div className="ps-wrap">
        <Text as="h2" className="ps-h2" field="contactHeading" value={heading || 'Contact us'} label="Contact heading" />
        {edit ? <ContactFields facts={facts} /> : (
        <div className="ps-contact-grid">
          {facts.address && (
            <div className="ps-contact-item is-address">
              <h3 className="ps-label">Address</h3>
              <p className="ps-big">{facts.address}</p>
              {maps && <a className="ps-link" href={maps} target="_blank" rel="noreferrer">Open in Google Maps</a>}
            </div>
          )}
          {hours.length > 0 && (
            <div className="ps-contact-item">
              <h3 className="ps-label">Opening hours</h3>
              <p className="ps-big">{hours.map((h) => <span key={h} className="ps-line">{h}</span>)}</p>
            </div>
          )}
          {(facts.phone || facts.email) && (
            <div className="ps-contact-item">
              <h3 className="ps-label">{facts.phone && facts.email ? 'Phone and email' : facts.phone ? 'Phone' : 'Email'}</h3>
              {facts.phone && <p className="ps-big"><a href={`tel:${digits(facts.phone)}`}>{facts.phone}</a></p>}
              {facts.email && <p className="ps-big ps-email"><a href={`mailto:${facts.email}`}>{facts.email}</a></p>}
            </div>
          )}
          {(web || facts.socials?.length > 0) && (
            <div className="ps-contact-item">
              <h3 className="ps-label">Online</h3>
              <ul className="ps-online">
                {web && <li><a href={web} target="_blank" rel="noreferrer" className="ps-break">{facts.website.replace(/^https?:\/\/(www\.)?/i, '').replace(/\/$/, '')}</a></li>}
                {(facts.socials || []).map((s) => (
                  <li key={s.url}><a href={s.url} target="_blank" rel="noreferrer">{s.network}</a></li>
                ))}
              </ul>
            </div>
          )}
        </div>
        )}
      </div>
    </section>
  )
}

/**
 * @param site { businessName, city, content: { copy, facts, menu, design }, photos: [{ id, role, url, caption }] }
 * @param designOverride optional partial design (the owner trying another look in the preview)
 * @param page true when the site is the whole browser page: the page behind it takes the site's paper colour
 */
export default function PublicSite({ site, designOverride, page = false }) {
  const edit = useEdit()
  const { businessName: name, city, content = {}, photos = [] } = site
  const copy = content.copy || {}
  const facts = content.facts || {}
  const raw = designOverride ? { ...content.design, ...designOverride, palette: undefined } : content.design
  const design = useMemo(() => safeDesign(raw, photos), [raw, photos])

  useEffect(() => { loadFonts([design.display, design.body]) }, [design.display, design.body])
  // Overscroll and the space under a short page match the site, not the defaults.
  useEffect(() => {
    if (!page) return undefined
    const root = document.documentElement
    root.style.setProperty('--s-paper', design.palette.paper)
    return () => root.style.removeProperty('--s-paper')
  }, [page, design.palette.paper])

  const byId = Object.fromEntries(photos.map((p) => [p.id, p]))
  const cover = design.coverPhotoId != null && design.heroStyle !== 'center' ? byId[design.coverPhotoId] : null
  const aboutPhoto = byId[design.aboutPhotoId] || null
  // Pictures stay under a third of the page: a photo shown in the hero or beside the about text never repeats.
  const ordered = design.photoOrder.map((id) => byId[id]).filter(Boolean)
  const galleryPhotos = ordered.filter((p) => p !== cover && p !== aboutPhoto)
  const teamPhotos = photos.filter((p) => p.role === 'team' && p !== aboutPhoto)

  const menuSections = content.menu?.sections || []
  const hasMenu = menuSections.some((s) => s.items?.length)
  const action = primaryAction(facts, name, city)
  const secondary = hasMenu ? { href: '#menu', label: copy.menuTitle || 'Menu' }
    : (facts.address || facts.phone || facts.email) && action?.short !== 'Directions' ? { href: '#contact', label: copy.contactHeading || 'Contact us' } : null

  const present = {
    about: paragraphs(copy.aboutText).length > 0,
    menu: hasMenu,
    gallery: galleryPhotos.length >= 2, // one leftover photo is not a gallery
    team: teamPhotos.length > 0,
    contact: !!(facts.address || facts.hours || facts.phone || facts.email || facts.website || facts.socials?.length),
  }
  // Nav labels stay short: the AI's menu and contact headings are written to double as labels; the rest are plain.
  const labels = { menu: copy.menuTitle || 'Menu', about: 'About', gallery: 'Photos', team: 'Team',
    contact: copy.contactHeading || 'Contact' }
  const navKeys = design.sectionOrder.filter((k) => present[k] && k !== 'team' && labels[k].length <= 24).slice(0, 3)

  const p = design.palette
  const style = {
    '--s-paper': p.paper, '--s-paper-2': p.paper2, '--s-ink': p.ink, '--s-ink-2': p.ink2, '--s-muted': p.muted,
    '--s-rule': p.rule, '--s-accent': p.accent, '--s-accent-ink': p.accentInk, '--s-accent-text': p.accentText,
    '--s-focus': p.focus, '--s-radius': `${design.radiusPx}px`,
    '--s-font-display': `"${design.display}", ${FONTS[design.display]?.fallback || 'serif'}`,
    '--s-font-body': `"${design.body}", ${FONTS[design.body]?.fallback || 'sans-serif'}`,
    '--s-display-weight': FONTS[design.display]?.weight || 400,
  }

  const sections = {
    about: <About key="about" copy={copy} photo={aboutPhoto} />,
    menu: <Menu key="menu" title={copy.menuTitle} sections={menuSections} />,
    gallery: <Gallery key="gallery" heading={copy.galleryHeading} photos={galleryPhotos} layout={design.galleryLayout} />,
    team: <Team key="team" heading={copy.teamHeading} photos={teamPhotos} />,
    contact: <Contact key="contact" heading={copy.contactHeading} facts={facts} name={name} city={city} />,
  }

  const hero = (
    <Hero key="hero" style={design.heroStyle} copy={copy} name={name} city={city} facts={facts} cover={cover}
      action={action} secondary={secondary} />
  )
  if (edit) {
    // The owner sees every section the page can have, even the ones that are hidden for want of content.
    present.about = true
    present.contact = true
  }

  return (
    <div className="ps" data-look={design.look} data-hero={design.heroStyle} style={style} id="top">
      <a className="ps-skip" href="#ps-main">Skip to content</a>
      <Nav name={name} action={action} links={navKeys.map((k) => ({ href: `#${k}`, label: labels[k] }))} />
      <main id="ps-main">
        {edit ? edit.frame('hero', hero) : hero}
        {design.sectionOrder.map((k) => (edit ? edit.frame(k, present[k] ? sections[k] : null) : present[k] ? sections[k] : null))}
      </main>
      <footer className="ps-footer">
        <div className="ps-wrap ps-footer-row">
          <span className="ps-wordmark">{name}</span>
          <span>{city}</span>
          <span className="ps-made">Made with Signboard</span>
        </div>
      </footer>
    </div>
  )
}
