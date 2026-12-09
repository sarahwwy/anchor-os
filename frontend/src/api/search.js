import { request } from './client'

export const searchApi = {
  search(q, { modules = [], limit = 5 } = {}) {
    const params = new URLSearchParams({ q, limit: String(limit) })
    if (modules.length) params.set('modules', modules.join(','))
    return request(`/api/search?${params.toString()}`)
  },
  modules() {
    return request('/api/search/modules')
  },
}
