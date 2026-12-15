import { useCallback, useEffect, useRef, useState } from 'react'
import { extOf } from '../uploads.js'
import Icon from './Icon.jsx'
import { disintegrate } from '../motion/disintegrate.js'


/**
 * One horizontal, scrollable row of file chips with previous and next buttons.
 * items: [{ key, name, detail, thumb, status, statusText, onRemove, removing }]
 */
export default function FileRow({ items, emptyText = 'No files yet.' }) {
  const ref = useRef(null)
  const [canLeft, setCanLeft] = useState(false)
  const [canRight, setCanRight] = useState(false)

  const update = useCallback(() => {
    const el = ref.current
    if (!el) return
    setCanLeft(el.scrollLeft > 2)
    setCanRight(el.scrollLeft + el.clientWidth < el.scrollWidth - 2)
  }, [])

  useEffect(() => {
    update()
    const el = ref.current
    if (!el) return
    el.addEventListener('scroll', update, { passive: true })
    const ro = new ResizeObserver(update)
    ro.observe(el)
    return () => {
      el.removeEventListener('scroll', update)
      ro.disconnect()
    }
  }, [update, items.length])

  const scroll = (dir) => {
    const still = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
    ref.current?.scrollBy({ left: dir * 250, behavior: still ? 'auto' : 'smooth' })
  }

  if (!items.length) {
    return <p className="file-row-empty">{emptyText}</p>
  }

  return (
    <div className={`file-row ${canLeft || canRight ? 'has-scroll' : ''}`}>
      <button type="button" className="file-row-arrow" onClick={() => scroll(-1)} disabled={!canLeft} aria-label="Scroll to earlier files">
        <Icon name="arrowLeft" size={16} /><span>Previous</span>
      </button>
      <div className="file-row-viewport">
        <div ref={ref} className="file-row-track" role="list">
          {items.map((it, i) => (
            <div key={it.key} className={`file-chip sb-stagger ${it.removing ? 'removing is-dust' : ''}`} role="listitem" title={it.name} style={{ '--i': Math.min(i, 6) }}>
              {it.thumb
                ? <img src={it.thumb} alt="" className="file-chip-thumb" loading="lazy" />
                : <div className="file-chip-thumb is-doc"><Icon name="file" size={18} /><span>{(extOf(it.name) || 'file').toUpperCase()}</span></div>}
              <div className="file-chip-text">
                <div className="file-chip-name">{it.name}</div>
                <div className="file-chip-detail">
                  {it.status && <span className={`sb-tag is-${it.status}`}>{it.statusText}</span>}
                  {it.detail && <span className="cap">{it.detail}</span>}
                </div>
              </div>
              {it.onRemove && (
                <button type="button" className="file-chip-remove" aria-label={`Remove ${it.name}`}
                  onClick={(e) => { disintegrate(e.currentTarget.closest('.file-chip')); it.onRemove() }} disabled={it.removing}>
                  <Icon name="x" size={14} /><span>{it.removing ? 'Removing' : 'Remove'}</span>
                </button>
              )}
            </div>
          ))}
        </div>
      </div>
      <button type="button" className="file-row-arrow" onClick={() => scroll(1)} disabled={!canRight} aria-label="Scroll to later files">
        <span>Next</span><Icon name="arrowRight" size={16} />
      </button>
    </div>
  )
}
