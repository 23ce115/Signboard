// Small presentation helpers shared by pages.
import { useEffect, useState } from 'react'

const REDUCE = '(prefers-reduced-motion: reduce)'

export function prefersReducedMotion() {
  return window.matchMedia?.(REDUCE).matches ?? false
}

/** True while the person asks for reduced motion; follows changes live. */
export function useReducedMotion() {
  const [reduce, setReduce] = useState(prefersReducedMotion)
  useEffect(() => {
    const mq = window.matchMedia?.(REDUCE)
    if (!mq) return undefined
    const on = () => setReduce(mq.matches)
    mq.addEventListener('change', on)
    return () => mq.removeEventListener('change', on)
  }, [])
  return reduce
}

export function timeAgo(iso) {
  if (!iso) return ''
  const s = Math.max(0, (Date.now() - new Date(iso).getTime()) / 1000)
  if (s < 45) return 'just now'
  const units = [[60, 'minute'], [3600, 'hour'], [86400, 'day'], [604800, 'week'], [2629800, 'month'], [31557600, 'year']]
  let label = 'minute'
  let value = Math.round(s / 60)
  for (let i = 0; i < units.length; i++) {
    const next = units[i + 1]
    if (!next || s < next[0]) { value = Math.max(1, Math.round(s / units[i][0])); label = units[i][1]; break }
  }
  return `${value} ${label}${value === 1 ? '' : 's'} ago`
}

/** Same rules as the backend slug, for the live preview on the Create page. */
export function previewSlug(name, city) {
  const s = `${name} ${city}`
    .normalize('NFD').replace(/\p{M}/gu, '')
    .toLowerCase().replace(/&/g, ' and ').replace(/['’]/g, '')
    .replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '')
  return s || 'your-business'
}
