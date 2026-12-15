// The design options a public site can use. They mirror backend DesignCatalog.java; the backend picks and
// validates, and this file checks again so a bad or missing design can never break the page.

/** Google Fonts query and the weight used for headings, for every font a look may use. */
export const FONTS = {
  Vollkorn: { q: 'Vollkorn:wght@600', weight: 600, fallback: 'Georgia, serif' },
  Fraunces: { q: 'Fraunces:opsz,wght@9..144,600', weight: 600, fallback: 'Georgia, serif' },
  'Hanken Grotesk': { q: 'Hanken+Grotesk:wght@400;500;600', weight: 600, fallback: 'system-ui, sans-serif' },
  'Young Serif': { q: 'Young+Serif', weight: 400, fallback: 'Georgia, serif' },
  'DM Serif Display': { q: 'DM+Serif+Display', weight: 400, fallback: 'Georgia, serif' },
  'Instrument Sans': { q: 'Instrument+Sans:wght@400;500;600', weight: 600, fallback: 'system-ui, sans-serif' },
  Ultra: { q: 'Ultra', weight: 400, fallback: 'Georgia, serif' },
  'Alfa Slab One': { q: 'Alfa+Slab+One', weight: 400, fallback: 'Georgia, serif' },
  Chivo: { q: 'Chivo:wght@400;500;700', weight: 700, fallback: 'system-ui, sans-serif' },
  Epilogue: { q: 'Epilogue:wght@400;500;600;700', weight: 700, fallback: 'system-ui, sans-serif' },
  'Bricolage Grotesque': { q: 'Bricolage+Grotesque:opsz,wght@12..96,700', weight: 700, fallback: 'system-ui, sans-serif' },
  'Schibsted Grotesk': { q: 'Schibsted+Grotesk:wght@700', weight: 700, fallback: 'system-ui, sans-serif' },
  Onest: { q: 'Onest:wght@700', weight: 700, fallback: 'system-ui, sans-serif' },
  'Hedvig Letters Serif': { q: 'Hedvig+Letters+Serif:opsz@12..24', weight: 400, fallback: 'Georgia, serif' },
  'Instrument Serif': { q: 'Instrument+Serif', weight: 400, fallback: 'Georgia, serif' },
  Geist: { q: 'Geist:wght@400;500;600', weight: 600, fallback: 'system-ui, sans-serif' },
  Oswald: { q: 'Oswald:wght@600;700', weight: 700, fallback: '"Arial Narrow", sans-serif' },
  'Barlow Condensed': { q: 'Barlow+Condensed:wght@700', weight: 700, fallback: '"Arial Narrow", sans-serif' },
  Archivo: { q: 'Archivo:wght@400;500;600', weight: 600, fallback: 'system-ui, sans-serif' },
}

const base = (paper, paper2, ink, ink2, muted, rule) => ({ paper, paper2, ink, ink2, muted, rule })

export const LOOKS = {
  garden: {
    label: 'Garden', display: ['Vollkorn', 'Fraunces'], body: 'Hanken Grotesk', radius: 'soft', hero: 'split',
    base: base('#F7F1DF', '#EEE6D1', '#072311', '#223C28', '#4D5D4C', '#C7C9B8'),
    accents: { leaf: ['#1F6A19', '#F8F5EA'], plum: ['#7A2B56', '#F8F5EA'], marigold: ['#D99A1E', '#072311'] },
  },
  cellar: {
    label: 'Cellar', display: ['Young Serif', 'DM Serif Display'], body: 'Instrument Sans', radius: 'round', hero: 'overlay',
    base: base('#0F0A06', '#19120E', '#EFE7D8', '#D3C9BB', '#9D9388', '#372F28'),
    accents: { rose: ['#E89F92', '#0F0A06'], ochre: ['#D5A13C', '#0F0A06'], sage: ['#8DC096', '#0F0A06'] },
  },
  stall: {
    label: 'Stall', display: ['Ultra', 'Alfa Slab One'], body: 'Chivo', radius: 'square', hero: 'center',
    base: base('#F9F3DB', '#F1E6C4', '#2D160F', '#492D24', '#694A3D', '#D2C2A6'),
    accents: { vermilion: ['#D01A00', '#FAF5E5'], cobalt: ['#1D54C1', '#FAF5E5'], green: ['#00792F', '#FAF5E5'] },
  },
  notice: {
    label: 'Notice board', display: ['Epilogue', 'Bricolage Grotesque'], body: 'Epilogue', radius: 'round', hero: 'split',
    base: base('#FEFDFB', '#F6F5F2', '#0D0D0D', '#292929', '#525252', '#DBDBD8'),
    accents: { teal: ['#00746D', '#FEFDFB'], blue: ['#1762B6', '#FEFDFB'], red: ['#BA2B2E', '#FEFDFB'] },
  },
  clinic: {
    label: 'Clinic', display: ['Schibsted Grotesk', 'Onest'], body: 'Instrument Sans', radius: 'round', hero: 'split',
    base: base('#FAF7EF', '#E9F8EF', '#0C1C16', '#26342F', '#54655D', '#CBD6C9'),
    accents: { green: ['#007948', '#F8FDFA'], blue: ['#0068A7', '#F8FDFA'], plum: ['#7B4487', '#F8FDFA'] },
  },
  atelier: {
    label: 'Atelier', display: ['Hedvig Letters Serif', 'Instrument Serif'], body: 'Geist', radius: 'square', hero: 'overlay',
    base: base('#F1F7F8', '#E5EDEF', '#030E1A', '#2F3943', '#58626A', '#C4CCCF'),
    accents: { orange: ['#E97219', '#030E1A'], rose: ['#E48393', '#030E1A'], gold: ['#E3AD4B', '#030E1A'] },
  },
  workshop: {
    label: 'Workshop', display: ['Oswald', 'Barlow Condensed'], body: 'Archivo', radius: 'square', hero: 'split',
    base: base('#ADAAA5', '#9E9B95', '#111114', '#262421', '#2D2B27', '#898680'),
    accents: { orange: ['#F65311', '#111114'], yellow: ['#EBC831', '#111114'], blue: ['#359BD9', '#111114'] },
  },
}

export const LOOK_IDS = Object.keys(LOOKS)
export const HERO_STYLES = ['overlay', 'split', 'center']
export const GALLERY_LAYOUTS = ['grid', 'strip', 'mosaic']
export const RADII = { square: 0, soft: 6, round: 14 }
export const SECTIONS = ['about', 'menu', 'gallery', 'team', 'contact']

const HEX = /^#[0-9A-Fa-f]{6}$/

function luminance(hex) {
  const c = [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16) / 255)
    .map((v) => (v <= 0.04045 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4))
  return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]
}

export function contrast(a, b) {
  const [x, y] = [luminance(a), luminance(b)].sort((p, q) => q - p)
  return (x + 0.05) / (y + 0.05)
}

/** The palette for a look and accent, with the same contrast fallbacks as the backend. */
export function paletteFor(lookId, accentId) {
  const look = LOOKS[lookId] || LOOKS.notice
  const [accent, accentInk0] = look.accents[accentId] || Object.values(look.accents)[0]
  const p = { ...look.base }
  const accentInk = contrast(accentInk0, accent) >= 4.5 ? accentInk0
    : contrast(p.ink, accent) >= contrast(p.paper, accent) ? p.ink : p.paper
  return {
    ...p,
    accent,
    accentInk,
    accentText: contrast(accent, p.paper) >= 4.5 ? accent : p.ink,
    focus: contrast(accent, p.paper) >= 3 ? accent : p.ink,
  }
}

/**
 * A complete, safe design from whatever the server sent (or nothing). Unknown values fall back to the look's
 * defaults; colours must be hex and readable on the paper; photo ids must be real photos of this site.
 */
export function safeDesign(raw, photos = []) {
  const d = raw && typeof raw === 'object' ? raw : {}
  const look = LOOKS[d.look] ? d.look : 'notice'
  const L = LOOKS[look]
  const accent = L.accents[d.accent] ? d.accent : Object.keys(L.accents)[0]
  let palette = paletteFor(look, accent)
  const sent = d.palette || {}
  const sentOk = ['paper', 'paper2', 'ink', 'ink2', 'muted', 'rule', 'accent', 'accentInk', 'accentText', 'focus']
    .every((k) => HEX.test(sent[k] || ''))
    && contrast(sent.ink, sent.paper) >= 4.5 && contrast(sent.muted, sent.paper) >= 4.5
    && contrast(sent.accentInk, sent.accent) >= 4.5 && contrast(sent.accentText, sent.paper) >= 4.5
  if (sentOk && d.look === look && d.accent === accent) palette = { ...sent }

  const display = L.display.includes(d.fonts?.display) ? d.fonts.display : L.display[0]
  const gallery = photos.filter((p) => p.role === 'gallery').map((p) => p.id)
  const team = photos.filter((p) => p.role === 'team').map((p) => p.id)
  const order = []
  for (const id of d.photoOrder || []) if (gallery.includes(id) && !order.includes(id)) order.push(id)
  for (const id of gallery) if (!order.includes(id)) order.push(id)
  const cover = gallery.includes(d.coverPhotoId) ? d.coverPhotoId : (order[0] ?? null)
  const aboutOk = d.aboutPhotoId != null && d.aboutPhotoId !== cover && (gallery.includes(d.aboutPhotoId) || team.includes(d.aboutPhotoId))
  const about = aboutOk ? d.aboutPhotoId : (order.find((id) => id !== cover) ?? team[0] ?? null)
  let hero = HERO_STYLES.includes(d.heroStyle) ? d.heroStyle : L.hero
  if (cover == null) hero = 'center'
  let galleryLayout = GALLERY_LAYOUTS.includes(d.galleryLayout) ? d.galleryLayout : (order.length <= 3 ? 'strip' : 'grid')
  if (galleryLayout === 'mosaic' && order.length < 5) galleryLayout = order.length <= 3 ? 'strip' : 'grid'
  const radius = RADII[d.radius] !== undefined ? d.radius : L.radius
  const sections = []
  for (const s of d.sectionOrder || []) if (SECTIONS.includes(s) && !sections.includes(s)) sections.push(s)
  for (const s of SECTIONS) if (!sections.includes(s)) sections.push(s)
  sections.splice(sections.indexOf('contact'), 1)
  sections.push('contact')

  return {
    look, label: L.label, accent, palette, display, body: L.body, heroStyle: hero, galleryLayout,
    radius, radiusPx: RADII[radius], coverPhotoId: cover, aboutPhotoId: about, photoOrder: order, sectionOrder: sections,
    reason: typeof d.reason === 'string' ? d.reason : '',
  }
}

/** Loads the two faces a site uses from Google Fonts, once. */
export function loadFonts(families) {
  const qs = families.filter((f, i) => FONTS[f] && families.indexOf(f) === i).map((f) => `family=${FONTS[f].q}`)
  if (!qs.length) return
  const href = `https://fonts.googleapis.com/css2?${qs.join('&')}&display=swap`
  let link = document.getElementById('ps-fonts')
  if (!link) {
    link = document.createElement('link')
    link.id = 'ps-fonts'
    link.rel = 'stylesheet'
    document.head.appendChild(link)
  }
  if (link.getAttribute('href') !== href) link.setAttribute('href', href)
}
