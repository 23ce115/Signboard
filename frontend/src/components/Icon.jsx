// One outline family, drawn for Signboard: 20px box, 1.5px stroke, round joins, currentColor.
// Always placed beside a text label; the svg itself is hidden from assistive tech.

const PATHS = {
  arrowUp: <><path d="M10 16V5" /><path d="M5.5 9.5 10 5l4.5 4.5" /></>,
  arrowDown: <><path d="M10 4v11" /><path d="M5.5 10.5 10 15l4.5-4.5" /></>,
  undo: <><path d="M7.5 5 4 8.5 7.5 12" /><path d="M4 8.5h7.5a4.5 4.5 0 0 1 0 9H9" /></>,
  redo: <><path d="M12.5 5 16 8.5 12.5 12" /><path d="M16 8.5H8.5a4.5 4.5 0 0 0 0 9H11" /></>,
  grip: <><path d="M7.5 5h.01M12.5 5h.01M7.5 10h.01M12.5 10h.01M7.5 15h.01M12.5 15h.01" strokeWidth="2.4" /></>,
  sparkle: <><path d="M10 3.5c.5 3.2 1.8 5.5 5.5 6.5-3.7 1-5 3.3-5.5 6.5-.5-3.2-1.8-5.5-5.5-6.5 3.7-1 5-3.3 5.5-6.5Z" /></>,
  eye: <><path d="M2.5 10s2.8-5 7.5-5 7.5 5 7.5 5-2.8 5-7.5 5-7.5-5-7.5-5Z" /><circle cx="10" cy="10" r="2.2" /></>,
  pencil: <><path d="M13.5 3.5 16.5 6.5 7 16H4v-3Z" /><path d="m11.5 5.5 3 3" /></>,
  arrowRight: <><path d="M4 10h11" /><path d="m11 5.5 4.5 4.5L11 14.5" /></>,
  arrowLeft: <><path d="M16 10H5" /><path d="M9 5.5 4.5 10 9 14.5" /></>,
  plus: <><path d="M10 4v12" /><path d="M4 10h12" /></>,
  check: <path d="m4.5 10.5 3.5 3.5 7.5-8" />,
  copy: <><rect x="7" y="7" width="9" height="9" rx="1.5" /><path d="M13 4.5H5.5A1 1 0 0 0 4.5 5.5V13" /></>,
  link: <><path d="M8.5 11.5a3 3 0 0 0 4.2 0l2.6-2.6a3 3 0 0 0-4.2-4.2L10 5.8" /><path d="M11.5 8.5a3 3 0 0 0-4.2 0l-2.6 2.6a3 3 0 0 0 4.2 4.2l1.1-1.1" /></>,
  upload: <><path d="M10 13V3.5" /><path d="m6 7.5 4-4 4 4" /><path d="M4 13v2.5A1 1 0 0 0 5 16.5h10a1 1 0 0 0 1-1V13" /></>,
  file: <><path d="M11.5 3H6a1 1 0 0 0-1 1v12a1 1 0 0 0 1 1h8a1 1 0 0 0 1-1V6.5Z" /><path d="M11.5 3v3.5H15" /></>,
  image: <><rect x="3.5" y="4" width="13" height="12" rx="1" /><circle cx="7.5" cy="8" r="1.3" /><path d="m4 14.5 4-4 3 3 2-2 3 3" /></>,
  menu: <><path d="M6 4.5h9.5" /><path d="M6 10h9.5" /><path d="M6 15.5h9.5" /><path d="M3.5 4.5h.01" /><path d="M3.5 10h.01" /><path d="M3.5 15.5h.01" /></>,
  people: <><circle cx="7.5" cy="7" r="2.5" /><path d="M3 16c.6-2.6 2.3-4 4.5-4s3.9 1.4 4.5 4" /><path d="M12.5 4.6a2.5 2.5 0 0 1 0 4.8" /><path d="M14 12.2c1.4.5 2.4 1.8 2.9 3.8" /></>,
  sun: <><circle cx="10" cy="10" r="3.2" /><path d="M10 2.5v1.8M10 15.7v1.8M2.5 10h1.8M15.7 10h1.8M4.7 4.7l1.3 1.3M14 14l1.3 1.3M4.7 15.3 6 14M14 6l1.3-1.3" /></>,
  moon: <path d="M15.8 12.3A6.5 6.5 0 0 1 7.7 4.2a6.5 6.5 0 1 0 8.1 8.1Z" />,
  pin: <><path d="M10 17s5-4.6 5-8.5a5 5 0 0 0-10 0C5 12.4 10 17 10 17Z" /><circle cx="10" cy="8.5" r="1.8" /></>,
  globe: <><circle cx="10" cy="10" r="6.5" /><path d="M3.5 10h13" /><path d="M10 3.5c1.8 1.9 2.7 4 2.7 6.5s-.9 4.6-2.7 6.5c-1.8-1.9-2.7-4-2.7-6.5s.9-4.6 2.7-6.5Z" /></>,
  note: <><path d="M5 3.5h10a1 1 0 0 1 1 1v11a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1v-11a1 1 0 0 1 1-1Z" /><path d="M7 7.5h6M7 10.5h6M7 13.5h3.5" /></>,
  refresh: <><path d="M15.5 8A6 6 0 0 0 4.6 7" /><path d="M4.5 3.5V7H8" /><path d="M4.5 12A6 6 0 0 0 15.4 13" /><path d="M15.5 16.5V13H12" /></>,
  x: <><path d="m5.5 5.5 9 9" /><path d="m14.5 5.5-9 9" /></>,
  lock: <><rect x="4.5" y="9" width="11" height="8" rx="1" /><path d="M7 9V6.5a3 3 0 0 1 6 0V9" /></>,
  brush: <><path d="M12.5 3.5 16.5 7.5 9 15H5v-4Z" /><path d="m10.5 5.5 4 4" /></>,
}

export default function Icon({ name, size = 20, className = '' }) {
  return (
    <svg className={`sb-icon ${className}`} width={size} height={size} viewBox="0 0 20 20" fill="none"
      stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true" focusable="false">
      {PATHS[name]}
    </svg>
  )
}
