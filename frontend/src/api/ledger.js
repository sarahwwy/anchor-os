import { getAuthToken, request } from './client'
import { resolveApiUrl } from '../utils/mobile'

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
  updateCategory(id, data) {
    return request(`/api/ledger/categories/${id}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  deleteCategory(id) {
    return request(`/api/ledger/categories/${id}`, {
      method: 'DELETE',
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

  // 预算与报表
  getBudgets(month) {
    const q = month ? `?month=${encodeURIComponent(month)}` : ''
    return request(`/api/ledger/budgets${q}`)
  },
  saveBudgets(data) {
    return request('/api/ledger/budgets', {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  copyBudgets(from, to) {
    return request(`/api/ledger/budgets/copy?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`, {
      method: 'POST',
    })
  },
  monthlyReport(month) {
    const q = month ? `?month=${encodeURIComponent(month)}` : ''
    return request(`/api/ledger/reports/monthly${q}`)
  },
  trendReport(months = 12) {
    return request(`/api/ledger/reports/trend?months=${months}`)
  },
  exportCsvUrl(year) {
    return resolveApiUrl(`/api/ledger/reports/export?year=${encodeURIComponent(year)}`)
  },

  // 微信账单导入
  async previewWechat(file) {
    const fd = new FormData()
    fd.append('file', file)
    const token = getAuthToken()
    const headers = token ? { Authorization: `Bearer ${token}` } : {}
    const res = await fetch(resolveApiUrl('/api/ledger/import/wechat/preview'), { method: 'POST', headers, body: fd })
    const payload = await res.json()
    if (!res.ok || payload.code !== 0) {
      throw new Error(payload?.message || '解析账单失败')
    }
    return payload.data
  },
  commitWechat(data) {
    return request('/api/ledger/import/wechat/commit', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  rollbackBatch(batchNo) {
    return request(`/api/ledger/import/batches/${encodeURIComponent(batchNo)}`, {
      method: 'DELETE',
    })
  },
  listImportRules() {
    return request('/api/ledger/import/rules')
  },
  deleteImportRule(id) {
    return request(`/api/ledger/import/rules/${id}`, { method: 'DELETE' })
  },

  // 跨模块联动
  syncFromMedical(recordId, data = {}) {
    return request(`/api/ledger/entries/from-medical/${recordId}`, {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  confirmSubscription(subId, data = {}) {
    return request(`/api/ledger/entries/from-subscription/${subId}`, {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  getRunwayExpense() {
    return request('/api/ledger/reports/runway-expense')
  },
}
