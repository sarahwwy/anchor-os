import { request } from './client'

export const healthExtraApi = {
  adjustMedicationStock(planId, data) {
    return request(`/api/health/medications/${planId}/stock`, {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  listMedicationStockLogs(planId) {
    return request(`/api/health/medications/${planId}/stock-logs`)
  },

  // 体检指标
  listIndicatorDefinitions() {
    return request('/api/health/indicators/definitions')
  },
  createIndicatorDefinition(data) {
    return request('/api/health/indicators/definitions', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  listIndicators(params = {}) {
    const sp = new URLSearchParams()
    Object.entries(params).forEach(([k, v]) => {
      if (v !== null && v !== undefined && v !== '') sp.set(k, String(v))
    })
    return request(`/api/health/indicators?${sp.toString()}`)
  },
  batchSaveIndicators(data) {
    return request('/api/health/indicators/batch', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  updateIndicator(id, data) {
    return request(`/api/health/indicators/${id}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  deleteIndicator(id) {
    return request(`/api/health/indicators/${id}`, { method: 'DELETE' })
  },
  trendIndicators(codes, range = '1y') {
    return request(`/api/health/indicators/trend?codes=${encodeURIComponent(codes.join(','))}&range=${range}`)
  },
  compareIndicators(dateA, dateB) {
    return request(`/api/health/indicators/compare?dateA=${encodeURIComponent(dateA)}&dateB=${encodeURIComponent(dateB)}`)
  },
  parseIndicatorText(text) {
    return request('/api/health/indicators/parse-text', {
      method: 'POST',
      body: JSON.stringify({ text }),
    })
  },
  exportIndicatorsCsvUrl(codes = [], range = 'all') {
    return `/api/health/indicators/export?codes=${encodeURIComponent(codes.join(','))}&range=${range}`
  },
}
