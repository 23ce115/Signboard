import Icon from './Icon.jsx'

export function Loading({ text = 'Loading' }) {
  return <p className="sb-loading" role="status">{text}</p>
}

export function Skeleton({ width = '100%', height = 14, className = '', style }) {
  return <div className={`sb-skel ${className}`} style={{ width, height, ...style }} aria-hidden="true" />
}

// Each state colour always carries a word beside it.
const WORDS = { danger: 'Error', warning: 'Check this', info: 'Note', success: 'Done' }
const ICONS = { danger: 'x', warning: 'note', info: 'note', success: 'check' }

export function Notice({ variant = 'info', children, onClose, className = '' }) {
  return (
    <div className={`sb-notice is-${variant} ${className}`} role={variant === 'danger' ? 'alert' : 'status'}>
      <span className="sb-notice-word"><Icon name={ICONS[variant] || 'note'} size={18} />{WORDS[variant] || WORDS.info}</span>
      <div className="sb-notice-body">{children}</div>
      {onClose && <button type="button" className="sb-quiet sb-notice-close" onClick={onClose}>Dismiss</button>}
    </div>
  )
}

export function ErrorAlert({ error, onRetry, onClose }) {
  if (!error) return null
  const message = typeof error === 'string' ? error : error.message
  return (
    <Notice variant="danger" onClose={onClose}>
      {message}
      {onRetry && (
        <>
          {' '}
          <button type="button" className="sb-quiet sb-inline-action" onClick={onRetry}>Try again</button>
        </>
      )}
    </Notice>
  )
}
