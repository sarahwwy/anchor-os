import { request } from './client'

export const ledgerApi = {
  // 账户
  listAccounts() {
    return request('/api/ledger/accounts')
  },
  createAccount(data) {
    return request('/api/ledger/accounts', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  updateAccount(id, data) {
    return request(`/api/ledger/accounts/${id}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  toggleAccountActive(id, active) {
    return request(`/api/ledger/accounts/${id}/active`, {
      method: 'PATCH',
      body: JSON.stringify({ active }),
    })
  },
  deleteAccount(id) {
    return request(`/api/ledger/accounts/${id}`, {
      method: 'DELETE',
    })
  },

  // 分类
  listCategories(direction) {
    const q = direction ? `?direction=${encodeURIComponent(direction)}` : ''
    return request(`/api/ledger/categories${q}`)
  },
  createCategory(data) {
    return request('/api/ledger/categories', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },

  // 流水
  listEntries(params = {}) {
    const sp = new URLSearchParams()
    Object.entries(params).forEach(([k, v]) => {
      if (v !== null && v !== undefined && v !== '') {
        sp.set(k, String(v))
      }
    })
    return request(`/api/ledger/entries?${sp.toString()}`)
  },
  createEntry(data) {
    return request('/api/ledger/entries', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  updateEntry(id, data) {
    return request(`/api/ledger/entries/${id}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  deleteEntry(id) {
    return request(`/api/ledger/entries/${id}`, {
      method: 'DELETE',
    })
  },
  recentUsed() {
    return request('/api/ledger/recent')
  },
}
