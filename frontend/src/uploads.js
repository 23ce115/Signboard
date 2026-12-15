// Upload rules, mirrored from the backend so the owner gets instant feedback.

export const MAX_BYTES = 10 * 1024 * 1024

const IMAGE_EXT = ['jpg', 'jpeg', 'png', 'webp']

export const ROLES = {
  menu: {
    label: 'Menu or price list',
    icon: 'bi-journal-richtext',
    help: 'Photos or PDFs of your menu, or a TXT/CSV price list.',
    ext: [...IMAGE_EXT, 'pdf', 'txt', 'csv'],
    accept: '.jpg,.jpeg,.png,.webp,.pdf,.txt,.csv',
    allowedText: 'JPG, PNG, WEBP, PDF, TXT or CSV',
  },
  gallery: {
    label: 'Gallery photos',
    icon: 'bi-images',
    help: 'Photos of your place, products or work.',
    ext: IMAGE_EXT,
    accept: '.jpg,.jpeg,.png,.webp',
    allowedText: 'JPG, PNG or WEBP',
  },
  team: {
    label: 'Team photos',
    icon: 'bi-people',
    help: 'Photos of you and your team.',
    ext: IMAGE_EXT,
    accept: '.jpg,.jpeg,.png,.webp',
    allowedText: 'JPG, PNG or WEBP',
  },
}

export const ROLE_KEYS = Object.keys(ROLES)

export function extOf(name) {
  const i = name.lastIndexOf('.')
  return i < 0 ? '' : name.slice(i + 1).toLowerCase()
}

export function isImageName(name) {
  return IMAGE_EXT.includes(extOf(name))
}

/** Returns an error string, or null when the file is acceptable for the role. */
export function checkFile(role, file) {
  const rule = ROLES[role]
  if (!rule.ext.includes(extOf(file.name))) return `${file.name} is not a ${rule.allowedText} file.`
  if (file.size === 0) return `${file.name} is empty.`
  if (file.size > MAX_BYTES) return `${file.name} is larger than 10 MB.`
  return null
}

export function formatSize(bytes) {
  if (bytes == null) return ''
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${Math.round(bytes / 1024)} KB`
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}
