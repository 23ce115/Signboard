import { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api } from '../api.js'
import PublicSite from '../site/PublicSite.jsx'
import { EditContext } from '../site/edit.jsx'
import { LOOKS, LOOK_IDS, safeDesign } from '../site/looks.js'
import Icon from '../components/Icon.jsx'
import { prefersReducedMotion } from '../ui.js'
import { warp } from '../motion/hyperspace.js'

/**
 * The live editor (Phase 4). The real public page, editable where it stands: click any wording or contact
 * detail to change it, reorder sections from the Sections rail (drag) or the arrows on each section, ask the AI
 * to rewrite one section, try or redesign the look. Undo, Redo and Reload work on the whole page; nothing
 * reaches the server until Save or Save and publish.
 */

const COPY_FIELDS = ['heroHeadline', 'heroSubheadline', 'aboutHeading', 'aboutText', 'menuTitle', 'contactHeading',
  'galleryHeading', 'teamHeading']
const FACT_FIELDS = ['address', 'hours', 'phone', 'email', 'website']
const LABELS = { hero: 'Top of the page', about: 'About', menu: 'Menu', gallery: 'Photos', team: 'Team', contact: 'Contact' }
const REWRITE = { hero: ['heroHeadline', 'heroSubheadline'], about: ['aboutHeading', 'aboutText'], menu: ['menuTitle'],
  gallery: ['galleryHeading'], team: ['teamHeading'], contact: ['contactHeading'] }
const HIDDEN_WHY = {
  menu: 'Hidden on your page: no menu or price list was found in your sources.',
  gallery: 'Hidden on your page: it appears once you have two or more photos besides the ones at the top and beside About.',
  team: 'Hidden on your page until you add team photos on the Sources step.',
}
const MAX_HISTORY = 100

function docFrom(view) {
  const c = view.content || {}
  const copy = Object.fromEntries(COPY_FIELDS.map((f) => [f, c.copy?.[f] || '']))
  const facts = Object.fromEntries(FACT_FIELDS.map((f) => [f, c.facts?.[f] || '']))
  const d = safeDesign(c.design, view.photos)
  return { copy, facts, sectionOrder: d.sectionOrder.filter((s) => s !== 'contact'), look: d.look }
}

const same = (a, b) => JSON.stringify(a) === JSON.stringify(b)

/** Which fields or sections differ between two versions, so undo and redo can point at what changed. */
function changes(a, b) {
  const out = []
  for (const f of COPY_FIELDS) if (a.copy[f] !== b.copy[f]) out.push(f)
  for (const f of FACT_FIELDS) if (a.facts[f] !== b.facts[f]) out.push(f)
  return out
}

export default function EditorPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const [view, setView] = useState(null) // the public view of the saved site
  const [status, setStatus] = useState(null)
  const [slug, setSlug] = useState(null)
  const [saved, setSaved] = useState(null)
  const hist = useRef(null) // { past, present, future }, kept in a ref so a save right after typing sees the typing
  const [, setTick] = useState(0)
  const rerender = () => setTick((t) => t + 1)
  const [typing, setTyping] = useState(false)
  const [busy, setBusy] = useState(null)
  const [rewriting, setRewriting] = useState(null)
  const [flash, setFlash] = useState([])
  const [error, setError] = useState(null)
  const [loadError, setLoadError] = useState(null)
  const [notice, setNotice] = useState(null)
  const [ask, setAsk] = useState(null) // 'leave' or 'reload' while unsaved changes would be lost
  const frames = useRef({})
  const flip = useRef(null)
  const publishBtn = useRef(null)

  const load = useCallback(async () => {
    setLoadError(null)
    setError(null)
    try {
      const [p, s] = await Promise.all([api.preview(id), api.getSite(id)])
      const doc = docFrom(p)
      setView(p)
      setStatus(s.status)
      setSlug(s.slug)
      setSaved(doc)
      hist.current = { past: [], present: doc, future: [] }
      rerender()
    } catch (e) {
      setLoadError(e)
    }
  }, [id])
  useEffect(() => { load() }, [load])
  useEffect(() => { if (view) document.title = `Edit: ${view.businessName}` }, [view])

  const present = hist.current?.present
  const dirty = !!present && (typing || !same(present, saved))

  // ------------------------------------------------------------------ history

  const commit = useCallback((change) => {
    const h = hist.current
    if (!h) return
    const next = change(h.present)
    if (same(next, h.present)) return
    hist.current = { past: [...h.past, h.present].slice(-MAX_HISTORY), present: next, future: [] }
    rerender()
  }, [])

  const point = (fields) => {
    setFlash(fields)
    if (!fields.length) return
    requestAnimationFrame(() => {
      const el = document.querySelector(`.sb-editor-canvas [data-field="${fields[0]}"]`)
      if (!el) return
      const r = el.getBoundingClientRect()
      if (r.top < 80 || r.bottom > window.innerHeight) {
        el.scrollIntoView({ block: 'center', behavior: prefersReducedMotion() ? 'auto' : 'smooth' })
      }
    })
  }
  useEffect(() => {
    if (!flash.length) return undefined
    const t = setTimeout(() => setFlash([]), 1800)
    return () => clearTimeout(t)
  }, [flash])

  const travel = useCallback((dir) => {
    document.activeElement?.blur?.() // keep what is being typed before stepping through history
    const h = hist.current
    if (!h) return
    const from = dir < 0 ? h.past : h.future
    if (!from.length) return
    const target = from[from.length - 1]
    if (!same(target.sectionOrder, h.present.sectionOrder)) snapshot(null)
    hist.current = dir < 0
      ? { past: h.past.slice(0, -1), present: target, future: [...h.future, h.present] }
      : { past: [...h.past, h.present], present: target, future: h.future.slice(0, -1) }
    point(changes(h.present, target))
    rerender()
  }, [])

  // ------------------------------------------------------------------ section order, with a FLIP glide

  /** Remembers where every section is, so the layout effect can glide them to their new places. */
  function snapshot(moved) {
    const tops = {}
    for (const [k, el] of Object.entries(frames.current)) if (el) tops[k] = el.getBoundingClientRect().top + window.scrollY
    flip.current = { tops, moved, scrollY: window.scrollY }
  }

  useLayoutEffect(() => {
    const f = flip.current
    if (!f) return
    flip.current = null
    const newTop = (k) => frames.current[k].getBoundingClientRect().top + window.scrollY
    // Keep the section that was moved where the owner's eye is, and let the page slide around it.
    if (f.moved && frames.current[f.moved] && f.tops[f.moved] != null) {
      window.scrollTo(0, f.scrollY + newTop(f.moved) - f.tops[f.moved])
    }
    if (prefersReducedMotion()) return
    const scrolled = window.scrollY - f.scrollY
    for (const [k, el] of Object.entries(frames.current)) {
      if (!el || f.tops[k] == null) continue
      const dy = f.tops[k] - newTop(k) + scrolled
      if (Math.abs(dy) < 1) continue
      el.animate([{ transform: `translateY(${dy}px)` }, { transform: 'none' }],
        { duration: 460, easing: 'cubic-bezier(0.16, 1, 0.3, 1)' })
    }
  })

  const reorder = useCallback((order, moved) => {
    document.activeElement?.blur?.()
    snapshot(moved)
    commit((d) => ({ ...d, sectionOrder: order }))
  }, [commit])

  const move = (key, by) => {
    const order = [...hist.current.present.sectionOrder]
    const i = order.indexOf(key)
    const j = i + by
    if (i < 0 || j < 0 || j >= order.length) return
    order.splice(i, 1)
    order.splice(j, 0, key)
    reorder(order, key)
  }

  // ------------------------------------------------------------------ server actions

  const save = async (publish) => {
    document.activeElement?.blur?.()
    const doc = hist.current?.present
    if (!doc) return false
    setBusy(publish ? 'publish' : 'save')
    setError(null)
    setNotice(null)
    try {
      const s = await api.saveContent(id, {
        copy: doc.copy, facts: doc.facts, sectionOrder: [...doc.sectionOrder, 'contact'], look: doc.look, publish,
      })
      const p = await api.preview(id)
      const fresh = docFrom(p)
      const wasLive = status === 'published'
      setView(p)
      setStatus(s.status)
      setSlug(s.slug)
      setSaved(fresh)
      // The server may tidy what was typed (spaces, an emptied heading). Show its version unless the owner kept typing.
      if (hist.current.present === doc) hist.current = { ...hist.current, present: fresh }
      rerender()
      if (publish) {
        const r = publishBtn.current?.getBoundingClientRect()
        if (!wasLive) await warp(r ? { x: r.left + r.width / 2, y: r.top + r.height / 2 } : {})
        setNotice({ text: wasLive ? 'Saved. Your live page shows the changes now.' : 'Published. Your page is live.', link: `/s/${s.slug}` })
      } else {
        setNotice({ text: s.status === 'published' ? 'Saved. Your live page shows the changes now.' : 'Saved as a draft. Only you can see it.' })
      }
      return true
    } catch (e) {
      setError(e)
      return false
    } finally {
      setBusy(null)
    }
  }

  const rewrite = async (section) => {
    document.activeElement?.blur?.()
    const fields = REWRITE[section]
    const current = Object.fromEntries(fields.map((f) => [f, hist.current.present.copy[f]]))
    setRewriting(section)
    setError(null)
    try {
      const r = await api.regenerate(id, section, current)
      commit((d) => ({ ...d, copy: { ...d.copy, ...r.copy } }))
      point(Object.keys(r.copy))
    } catch (e) {
      setError(e)
    } finally {
      setRewriting(null)
    }
  }

  const redesign = async () => {
    document.activeElement?.blur?.()
    setBusy('redesign')
    setError(null)
    try {
      await api.redesign(id)
      const p = await api.preview(id)
      const fresh = docFrom(p)
      const h = hist.current
      const orderUntouched = same(h.present.sectionOrder, saved.sectionOrder)
      setView(p)
      // The new look is saved already. Unsaved wording stays; an order the owner has not touched follows the new design.
      setSaved((sv) => ({ ...sv, look: fresh.look, sectionOrder: orderUntouched ? fresh.sectionOrder : sv.sectionOrder }))
      if (orderUntouched && !same(fresh.sectionOrder, h.present.sectionOrder)) snapshot(null)
      commit((d) => ({ ...d, look: fresh.look, sectionOrder: orderUntouched ? fresh.sectionOrder : d.sectionOrder }))
      setNotice({ text: `New look: ${LOOKS[fresh.look]?.label}. ${p.content?.design?.reason || ''}`.trim() })
    } catch (e) {
      setError(e)
    } finally {
      setBusy(null)
    }
  }

  const leave = () => (dirty ? setAsk('leave') : navigate(`/sites/${id}/edit`))
  const reload = () => (dirty ? setAsk('reload') : load())

  // ------------------------------------------------------------------ keyboard and leaving

  useEffect(() => {
    const onKey = (e) => {
      const mod = e.ctrlKey || e.metaKey
      if (!mod) return
      const k = e.key.toLowerCase()
      if (k === 's') { e.preventDefault(); if (!busy) save(false); return }
      // Inside a text the browser's own undo works on the letters; outside it, undo works on the page.
      if (document.activeElement?.isContentEditable) return
      if (k === 'z' && !e.shiftKey) { e.preventDefault(); travel(-1) }
      if ((k === 'z' && e.shiftKey) || k === 'y') { e.preventDefault(); travel(1) }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  })

  useEffect(() => {
    if (!dirty) return undefined
    const warn = (e) => { e.preventDefault(); e.returnValue = '' }
    window.addEventListener('beforeunload', warn)
    return () => window.removeEventListener('beforeunload', warn)
  }, [dirty])

  // ------------------------------------------------------------------ the page being edited

  const shown = useMemo(() => {
    if (!view || !present) return null
    const facts = { ...(view.content?.facts || {}) }
    for (const f of FACT_FIELDS) { if (present.facts[f]) facts[f] = present.facts[f]; else delete facts[f] }
    return {
      ...view,
      content: {
        ...view.content,
        copy: present.copy,
        facts,
        design: { ...view.content?.design, sectionOrder: [...present.sectionOrder, 'contact'] },
      },
    }
  }, [view, present])
  const savedLook = view ? safeDesign(view.content?.design, view.photos).look : null
  const override = present && present.look !== savedLook ? { look: present.look, accent: undefined, fonts: undefined } : null

  const edit = useMemo(() => ({
    setText: (kind, field, value) => commit((d) => (kind === 'fact'
      ? { ...d, facts: { ...d.facts, [field]: value } }
      : { ...d, copy: { ...d.copy, [field]: value } })),
    typing: setTyping,
    flash,
    frame: (key, node) => {
      const order = present.sectionOrder
      const movable = order.includes(key)
      return (
        <Frame key={key} id={key} node={node} frameRef={(el) => { frames.current[key] = el }}
          index={order.indexOf(key)} count={order.length} movable={movable}
          onMove={(by) => move(key, by)} onRewrite={() => rewrite(key)}
          rewriting={rewriting === key} disabled={!!rewriting || !!busy} />
      )
    },
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }), [commit, flash, present, rewriting, busy])

  // Links on the page would leave the editor; section links still scroll.
  const onCanvasClick = (e) => {
    const a = e.target.closest('a')
    if (!a) return
    e.preventDefault()
    const hash = a.getAttribute('href')
    if (hash?.startsWith('#') && hash.length > 1) {
      document.querySelector(`.sb-editor-canvas ${hash === '#top' ? '.ps' : `[id="${hash.slice(1)}"]`}`)
        ?.scrollIntoView({ behavior: prefersReducedMotion() ? 'auto' : 'smooth' })
    }
  }

  if (loadError) {
    const notBuilt = loadError.status === 400
    return (
      <div className="sb-editor-empty">
        <h1 className="sb-display-m">{notBuilt ? 'Nothing to edit yet' : 'The editor could not open'}</h1>
        <p className="sb-body">{notBuilt ? 'Build the site first. The editor works on the finished page.' : loadError.message}</p>
        <div className="sb-actions">
          {notBuilt
            ? <Link to={`/sites/${id}/confirm`} className="btn btn-sb"><span>Go to the build step</span><Icon name="arrowRight" /></Link>
            : <button type="button" className="btn btn-sb" onClick={load}><Icon name="refresh" /><span>Try again</span></button>}
          <Link to={`/sites/${id}`} className="btn btn-ghost">Back to the site</Link>
        </div>
      </div>
    )
  }
  if (!view || !present) return <p className="sb-preview-loading" aria-busy="true">Opening the editor…</p>

  const h = hist.current
  const live = status === 'published'
  const state = busy === 'save' || busy === 'publish' ? 'Saving…' : dirty ? 'Unsaved changes' : 'All changes saved'

  return (
    <div className="sb-editor">
      <div className="sb-editor-bar" role="region" aria-label="Editor controls">
        <button type="button" className="sb-preview-back sb-quiet" onClick={leave}><Icon name="arrowLeft" size={16} />Builder</button>
        <div className="sb-editor-group" role="group" aria-label="History">
          <button type="button" className="sb-tool" onClick={() => travel(-1)} disabled={!h.past.length} title="Undo (Ctrl+Z)">
            <Icon name="undo" size={18} /><span>Undo</span>
          </button>
          <button type="button" className="sb-tool" onClick={() => travel(1)} disabled={!h.future.length} title="Redo (Ctrl+Shift+Z)">
            <Icon name="redo" size={18} /><span>Redo</span>
          </button>
          <button type="button" className="sb-tool" onClick={reload} disabled={!!busy} title="Throw away unsaved changes and load the saved page">
            <Icon name="refresh" size={18} /><span>Reload</span>
          </button>
        </div>
        <span className={`sb-editor-state ${dirty ? 'is-dirty' : ''}`} role="status" aria-live="polite">
          <span className="sb-editor-dot" aria-hidden="true" />{state}
        </span>
        <div className="sb-editor-group sb-editor-design">
          <label className="sb-preview-look">
            <span>Look</span>
            <select value={present.look} disabled={!!busy}
              onChange={(e) => { const look = e.target.value; commit((d) => ({ ...d, look })) }}>
              {LOOK_IDS.map((l) => <option key={l} value={l}>{LOOKS[l].label}{l === savedLook ? ' (saved)' : ''}</option>)}
            </select>
          </label>
          <button type="button" className={`btn btn-ghost btn-sm ${busy === 'redesign' ? 'is-busy' : ''}`} disabled={!!busy || !!rewriting} onClick={redesign}>
            <Icon name="brush" size={16} /><span>{busy === 'redesign' ? 'Redesigning…' : 'Redesign with AI'}</span>
          </button>
        </div>
        <div className="sb-preview-actions">
          <button type="button" className={`btn btn-ghost btn-sm ${busy === 'save' ? 'is-busy' : ''}`} disabled={!!busy || !dirty} onClick={() => save(false)}>
            <Icon name="check" size={16} /><span>{busy === 'save' ? 'Saving…' : 'Save'}</span>
          </button>
          <button type="button" ref={publishBtn} className={`btn btn-sb btn-sm ${busy === 'publish' ? 'is-busy' : ''}`}
            disabled={!!busy || (live && !dirty)} onClick={() => save(true)}>
            <Icon name="globe" size={16} />
            <span>{busy === 'publish' ? 'Publishing…' : live ? 'Save and update live page' : 'Save and publish'}</span>
          </button>
        </div>
      </div>

      {ask && (
        <div className="sb-editor-ask" role="alertdialog" aria-label="Unsaved changes">
          <span>{ask === 'leave' ? 'You have unsaved changes. Save them before you go?' : 'Reload throws away your unsaved changes.'}</span>
          {ask === 'leave' && (
            <button type="button" className="btn btn-sb btn-sm" onClick={async () => { setAsk(null); if (await save(false)) navigate(`/sites/${id}/edit`) }}>Save and leave</button>
          )}
          <button type="button" className="btn btn-ghost btn-sm" onClick={() => { const a = ask; setAsk(null); if (a === 'leave') navigate(`/sites/${id}/edit`); else load() }}>
            {ask === 'leave' ? 'Leave without saving' : 'Throw away and reload'}
          </button>
          <button type="button" className="sb-quiet" onClick={() => setAsk(null)}>Keep editing</button>
        </div>
      )}
      {error && (
        <div className="sb-preview-error" role="alert">
          {error.message}
          <button type="button" className="sb-quiet" onClick={() => setError(null)}>Dismiss</button>
        </div>
      )}
      {notice && (
        <div className="sb-editor-notice sb-pop" role="status">
          <Icon name="check" size={16} />
          <span>{notice.text}</span>
          {notice.link && <a href={notice.link} target="_blank" rel="noreferrer">Open {notice.link}</a>}
          <button type="button" className="sb-quiet" onClick={() => setNotice(null)}>Dismiss</button>
        </div>
      )}

      <div className="sb-editor-body">
        <SectionRail order={present.sectionOrder} hiddenKeys={hiddenKeys(view)} onReorder={reorder} disabled={!!busy || !!rewriting} />
        <div className="sb-editor-canvas" onClickCapture={onCanvasClick}>
          <p className="sb-editor-hint"><Icon name="pencil" size={16} />Click any words or contact details to change them. Facts you type are shown as you typed them.</p>
          <EditContext.Provider value={edit}>
            <PublicSite site={shown} designOverride={override} />
          </EditContext.Provider>
        </div>
      </div>
    </div>
  )
}

/** Sections that have nothing to show on the public page. */
function hiddenKeys(view) {
  const c = view.content || {}
  const d = safeDesign(c.design, view.photos)
  const photos = view.photos || []
  const hasMenu = (c.menu?.sections || []).some((s) => s.items?.length)
  const cover = d.heroStyle !== 'center' ? d.coverPhotoId : null
  const gallery = d.photoOrder.filter((pid) => pid !== cover && pid !== d.aboutPhotoId)
  const team = photos.filter((p) => p.role === 'team' && p.id !== d.aboutPhotoId)
  return [!hasMenu && 'menu', gallery.length < 2 && 'gallery', !team.length && 'team'].filter(Boolean)
}

/** One section of the page, with its own small toolbar: its name, move up and down, and Rewrite with AI. */
function Frame({ id, node, frameRef, index, count, movable, onMove, onRewrite, rewriting, disabled }) {
  const fixed = id === 'hero' ? 'Always first' : id === 'contact' ? 'Always last' : null
  return (
    <div ref={frameRef} className={`sb-frame ${node ? '' : 'is-hidden'} ${rewriting ? 'is-writing' : ''}`} data-frame={id}>
      <div className="sb-frame-pin"><div className="sb-frame-bar" role="toolbar" aria-label={`${LABELS[id]} section`}>
        <span className="sb-frame-name">{LABELS[id]}</span>
        {fixed && <span className="sb-frame-fixed"><Icon name="lock" size={14} />{fixed}</span>}
        {movable && (
          <>
            <button type="button" className="sb-frame-btn" onClick={() => onMove(-1)} disabled={disabled || index === 0}
              aria-label={`Move ${LABELS[id]} up`}><Icon name="arrowUp" size={16} /></button>
            <button type="button" className="sb-frame-btn" onClick={() => onMove(1)} disabled={disabled || index === count - 1}
              aria-label={`Move ${LABELS[id]} down`}><Icon name="arrowDown" size={16} /></button>
          </>
        )}
        {node && REWRITE[id] && (
          <button type="button" className="sb-frame-btn is-ai" onClick={onRewrite} disabled={disabled}>
            <Icon name="sparkle" size={16} /><span>{rewriting ? 'Writing…' : 'Rewrite with AI'}</span>
          </button>
        )}
      </div></div>
      {node || <p className="sb-frame-hidden"><Icon name="eye" size={16} />{HIDDEN_WHY[id]}</p>}
      {rewriting && <span className="sb-frame-scan" aria-hidden="true" />}
    </div>
  )
}

/**
 * The Sections rail: the page's order as a short list. Drag a section by its handle (mouse, pen or touch) or
 * use Alt with the arrow keys; click a name to jump to it. The hero and contact sections do not move.
 */
function SectionRail({ order, hiddenKeys: hidden, onReorder, disabled }) {
  const list = useRef(null)
  const [drag, setDrag] = useState(null) // { key, from, to, dy, h }
  const [open, setOpen] = useState(false) // small screens fold the rail away

  const jump = (key) => {
    document.querySelector(`.sb-editor-canvas [data-frame="${key}"]`)
      ?.scrollIntoView({ block: 'start', behavior: prefersReducedMotion() ? 'auto' : 'smooth' })
  }

  const start = (e, key) => {
    if (disabled || e.button > 0) return
    const item = e.currentTarget.closest('li')
    const h = item.getBoundingClientRect().height + 6 // the list's gap
    e.currentTarget.setPointerCapture(e.pointerId)
    setDrag({ key, from: order.indexOf(key), to: order.indexOf(key), y0: e.clientY, dy: 0, h })
  }
  const moveTo = (e) => {
    if (!drag) return
    const dy = e.clientY - drag.y0
    const to = Math.max(0, Math.min(order.length - 1, drag.from + Math.round(dy / drag.h)))
    setDrag({ ...drag, dy, to })
  }
  const end = () => {
    if (!drag) return
    const { key, from, to } = drag
    setDrag(null)
    if (from === to) return
    const next = [...order]
    next.splice(from, 1)
    next.splice(to, 0, key)
    onReorder(next, key)
  }
  const keyMove = (e, key) => {
    if (!e.altKey || (e.key !== 'ArrowUp' && e.key !== 'ArrowDown')) return
    e.preventDefault()
    const i = order.indexOf(key)
    const j = i + (e.key === 'ArrowUp' ? -1 : 1)
    if (j < 0 || j >= order.length) return
    const next = [...order]
    next.splice(i, 1)
    next.splice(j, 0, key)
    onReorder(next, key)
    requestAnimationFrame(() => list.current?.querySelector(`[data-key="${key}"] .sb-rail-name`)?.focus())
  }

  const shift = (i) => {
    if (!drag || i === drag.from) return 0
    if (drag.from < drag.to && i > drag.from && i <= drag.to) return -drag.h
    if (drag.from > drag.to && i < drag.from && i >= drag.to) return drag.h
    return 0
  }

  const fixedItem = (key, note) => (
    <li className="sb-rail-item is-fixed">
      <span className="sb-rail-grip" aria-hidden="true"><Icon name="lock" size={14} /></span>
      <button type="button" className="sb-rail-name" onClick={() => jump(key)}>{LABELS[key]}</button>
      <span className="sb-rail-note">{note}</span>
    </li>
  )

  return (
    <aside className={`sb-rail ${open ? 'is-open' : ''}`} aria-label="Sections">
      <h2 className="sb-rail-title">Sections</h2>
      <button type="button" className="sb-rail-toggle" aria-expanded={open} onClick={() => setOpen((o) => !o)}>
        <Icon name="menu" size={16} /><span>{open ? 'Hide the section order' : 'Change the section order'}</span>
      </button>
      <p className="sb-rail-help">Drag to reorder, or select one and press Alt with an arrow key.</p>
      <ol className="sb-rail-list" ref={list}>
        {fixedItem('hero', 'First')}
        {order.map((key, i) => (
          <li key={key} data-key={key}
            className={`sb-rail-item ${drag?.key === key ? 'is-dragging' : ''} ${hidden.includes(key) ? 'is-off' : ''}`}
            style={drag ? { transform: `translateY(${drag.key === key ? drag.dy : shift(i)}px)` } : undefined}>
            <span className="sb-rail-grip" onPointerDown={(e) => start(e, key)} onPointerMove={moveTo}
              onPointerUp={end} onPointerCancel={end} aria-hidden="true" title="Drag to move">
              <Icon name="grip" size={16} />
            </span>
            <button type="button" className="sb-rail-name" onClick={() => jump(key)} onKeyDown={(e) => keyMove(e, key)}
              aria-label={`${LABELS[key]}, position ${i + 1} of ${order.length}${hidden.includes(key) ? ', hidden on your page' : ''}`}>
              {LABELS[key]}
            </button>
            {hidden.includes(key) && <span className="sb-rail-note">Hidden</span>}
          </li>
        ))}
        {fixedItem('contact', 'Last')}
      </ol>
    </aside>
  )
}
