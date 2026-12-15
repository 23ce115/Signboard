import { createContext, useContext, useLayoutEffect, useRef } from 'react'

// In-place editing for the public page. PublicSite renders exactly the same markup for visitors; inside the
// editor it is wrapped in an EditContext and its words become editable where they stand.

export const EditContext = createContext(null)
export const useEdit = () => useContext(EditContext)

// Chrome and Safari can keep pasted or typed text plain; older Firefox only knows "true", so paste is
// cleaned by hand as well.
const EDITABLE = (() => {
  if (typeof document === 'undefined') return 'true'
  try {
    const d = document.createElement('div')
    d.contentEditable = 'plaintext-only'
    return d.contentEditable === 'plaintext-only' ? 'plaintext-only' : 'true'
  } catch {
    return 'true'
  }
})()

function readText(el, multiline) {
  const t = (el.innerText || '').replace(/ /g, ' ')
  if (!multiline) return t.replace(/\s*\n\s*/g, ' ').replace(/ {2,}/g, ' ').trim()
  return t.split('\n').map((l) => l.replace(/ {2,}/g, ' ').trim()).join('\n').replace(/\n{3,}/g, '\n\n').trim()
}

/**
 * Text that the owner can change where it stands. Outside the editor it is a plain element.
 * kind: 'copy' (wording) or 'fact' (a contact detail the owner types).
 */
export function Text({ as: Tag = 'span', field, value, kind = 'copy', multiline = false, className = '', placeholder, label, children }) {
  const edit = useEdit()
  const ref = useRef(null)
  const shown = value || ''

  // The DOM is the source of truth while the owner types; undo, redo and AI rewrites write it back.
  useLayoutEffect(() => {
    const el = ref.current
    if (!el || !edit) return
    if (document.activeElement !== el && (el.textContent === '' ? '' : readText(el, multiline)) !== shown) el.textContent = shown
  })

  if (!edit) return children !== undefined ? <Tag className={className}>{children}</Tag> : (shown ? <Tag className={className}>{shown}</Tag> : null)

  const commit = (el) => {
    const next = readText(el, multiline)
    if (next !== shown) edit.setText(kind, field, next)
    edit.typing(false)
  }

  return (
    <Tag
      ref={ref}
      className={`${className} ps-editable ${multiline ? 'is-multiline' : ''} ${shown ? '' : 'is-empty'} ${edit.flash?.includes(field) ? 'is-new' : ''}`}
      contentEditable={EDITABLE}
      suppressContentEditableWarning
      spellCheck
      role="textbox"
      aria-multiline={multiline}
      aria-label={label || placeholder}
      data-field={field}
      data-placeholder={placeholder}
      onInput={(e) => {
        edit.typing(true)
        e.currentTarget.classList.toggle('is-empty', !e.currentTarget.textContent)
      }}
      onBlur={(e) => commit(e.currentTarget)}
      onKeyDown={(e) => {
        if (e.key === 'Enter' && !multiline) { e.preventDefault(); e.currentTarget.blur() }
        if (e.key === 'Escape') { e.currentTarget.textContent = shown; edit.typing(false); e.currentTarget.blur() }
      }}
      onPaste={(e) => {
        e.preventDefault()
        let t = e.clipboardData.getData('text/plain')
        if (!multiline) t = t.replace(/\s*\n\s*/g, ' ')
        document.execCommand('insertText', false, t)
      }}
    />
  )
}
