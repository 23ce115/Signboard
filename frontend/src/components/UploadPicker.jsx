import { useEffect, useMemo, useRef, useState } from 'react'
import FileRow from './FileRow.jsx'
import Icon from './Icon.jsx'
import { Notice } from './Status.jsx'
import { ROLES, checkFile, formatSize, isImageName } from '../uploads.js'

const ROLE_ICON = { menu: 'menu', gallery: 'image', team: 'people' }

/**
 * Drag-and-drop (or click) picker for one role. Files are checked in the browser (type and size)
 * and shown in a horizontal row; the parent uploads them.
 * value: File[]; onChange(File[])
 */
export default function UploadPicker({ role, value, onChange, disabled, title, compact }) {
  const rule = ROLES[role]
  const inputRef = useRef(null)
  const [errors, setErrors] = useState([])
  const [dragging, setDragging] = useState(false)

  // Thumbnails for images; revoked when the list changes.
  const thumbs = useMemo(() => value.map((f) => (isImageName(f.name) ? URL.createObjectURL(f) : null)), [value])
  useEffect(() => () => thumbs.forEach((u) => u && URL.revokeObjectURL(u)), [thumbs])

  const addFiles = (picked) => {
    const bad = []
    const good = []
    for (const f of picked) {
      const err = checkFile(role, f)
      if (err) bad.push(err)
      else if (!value.some((v) => v.name === f.name && v.size === f.size) && !good.some((g) => g.name === f.name && g.size === f.size)) good.push(f)
    }
    setErrors(bad)
    if (good.length) onChange([...value, ...good])
  }

  const onInput = (e) => {
    addFiles(Array.from(e.target.files || []))
    e.target.value = '' // allow choosing the same file again after removing it
  }

  const onDrop = (e) => {
    e.preventDefault()
    setDragging(false)
    if (!disabled) addFiles(Array.from(e.dataTransfer.files || []))
  }

  const items = value.map((f, i) => ({
    key: `${f.name}-${f.size}-${i}`,
    name: f.name,
    detail: formatSize(f.size),
    thumb: thumbs[i],
    onRemove: disabled ? null : () => onChange(value.filter((_, j) => j !== i)),
  }))

  return (
    <div className="sb-picker">
      <div
        className={`sb-drop ${dragging ? 'dragging' : ''} ${disabled ? 'disabled' : ''}`}
        role="button" tabIndex={0}
        aria-label={`${title || rule.label}: choose or drop files`}
        onClick={() => inputRef.current?.click()}
        onKeyDown={(e) => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); inputRef.current?.click() } }}
        onDragOver={(e) => { e.preventDefault(); setDragging(true) }}
        onDragLeave={() => setDragging(false)}
        onDrop={onDrop}
      >
        <span className="sb-drop-icon"><Icon name={dragging ? 'upload' : ROLE_ICON[role]} size={22} /></span>
        <div className="sb-drop-text">
          <div className="sb-drop-title">{title || rule.label}</div>
          <div className="sb-drop-help">{compact ? `${rule.allowedText}, up to 10 MB each.` : `${rule.help} ${rule.allowedText}, up to 10 MB each.`}</div>
        </div>
        <span className="sb-drop-cta"><Icon name="plus" size={16} />{dragging ? 'Drop to add' : 'Choose files'}</span>
        <input ref={inputRef} type="file" multiple accept={rule.accept} onChange={onInput} disabled={disabled}
          className="sb-visually-hidden-input" tabIndex={-1} aria-hidden="true" data-role={role} />
      </div>
      {errors.length > 0 && (
        <Notice variant="warning" className="is-compact" onClose={() => setErrors([])}>
          {errors.map((e) => <div key={e}>{e}</div>)}
        </Notice>
      )}
      {value.length > 0 && <div className="mt-2"><FileRow items={items} /></div>}
    </div>
  )
}
