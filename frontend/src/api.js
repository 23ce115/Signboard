// Small API helper. Every call returns parsed JSON or throws an ApiError with a readable message.

export class ApiError extends Error {
  constructor(message, status, fields = {}) {
    super(message)
    this.status = status
    this.fields = fields
  }
}

const BASE = import.meta.env.VITE_API_BASE || ''

async function request(method, path, body) {
  const opts = { method, headers: {}, credentials: 'include' }
  if (body instanceof FormData) {
    opts.body = body // the browser sets the multipart boundary
  } else if (body !== undefined) {
    opts.headers['Content-Type'] = 'application/json'
    opts.body = JSON.stringify(body)
  }

  let res
  try {
    res = await fetch(BASE + path, opts)
  } catch {
    throw new ApiError('Cannot reach the server. Is the backend running?', 0)
  }

  if (res.status === 204) return null
  const text = await res.text()
  let data = null
  if (text) {
    try { data = JSON.parse(text) } catch { data = null }
  }
  if (!res.ok) {
    const message = data?.error || `Request failed (${res.status}).`
    throw new ApiError(message, res.status, data?.fields || {})
  }
  return data
}

export const api = {
  listSites: () => request('GET', '/api/sites'),
  createSite: (data) => request('POST', '/api/sites', data),
  getSite: (id) => request('GET', `/api/sites/${id}`),
  updateSite: (id, data) => request('PUT', `/api/sites/${id}`, data),
  uploadSources: (id, role, files, captions = []) => {
    const form = new FormData()
    form.append('role', role)
    files.forEach((f, i) => {
      form.append('files', f)
      form.append('captions', captions[i] || '')
    })
    return request('POST', `/api/sites/${id}/sources`, form)
  },
  updateCaption: (id, sourceId, caption) => request('PUT', `/api/sites/${id}/sources/${sourceId}`, { caption }),
  deleteSource: (id, sourceId) => request('DELETE', `/api/sites/${id}/sources/${sourceId}`),
  build: (id) => request('POST', `/api/sites/${id}/build`),
  resolve: (id, answers) => request('POST', `/api/sites/${id}/resolve`, { answers }),
  preview: (id) => request('GET', `/api/sites/${id}/preview`),
  saveContent: (id, body) => request('PUT', `/api/sites/${id}/content`, body),
  regenerate: (id, section, current) => request('POST', `/api/sites/${id}/regenerate/${section}`, { current }),
  redesign: (id) => request('POST', `/api/sites/${id}/redesign`),
  publish: (id) => request('POST', `/api/sites/${id}/publish`),
  unpublish: (id) => request('POST', `/api/sites/${id}/unpublish`),
  publicSite: (slug) => request('GET', `/api/public/${encodeURIComponent(slug)}`),
}

export const fileUrl = (path) => (path ? BASE + path : null)
