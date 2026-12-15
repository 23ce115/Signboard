// The signboard: Signboard's one recurring object. An enamel-on-ink plate with a gilt
// pinstripe and four screws, lettered in the display face. Used as the hero on Home,
// as the live preview on Create, and as each site's tile in the list.

export default function SignPlate({ name, city, footer, size = 'md', blank = false, className = '', children }) {
  return (
    <div className={`sb-plate is-${size} ${blank ? 'is-blank' : ''} ${className}`}>
      <span className="sb-plate-paint" aria-hidden="true" />
      <span className="sb-screw tl" aria-hidden="true" />
      <span className="sb-screw tr" aria-hidden="true" />
      <span className="sb-screw bl" aria-hidden="true" />
      <span className="sb-screw br" aria-hidden="true" />
      <div className="sb-plate-inner">
        {children || (
          <>
            <div className="sb-plate-name">{name}</div>
            <div className="sb-plate-rule" aria-hidden="true" />
            <div className="sb-plate-city">{city}</div>
          </>
        )}
      </div>
      {footer && <div className="sb-plate-footer">{footer}</div>}
    </div>
  )
}
