import { request } from './client'

export const adminApi = {
  // 1. 系统公告
  listAnnouncements(params = {}) {
    const q = new URLSearchParams()
    if (params.keyword) q.set('keyword', params.keyword)
    if (params.status && params.status !== 'ALL') q.set('status', params.status)
    const qs = q.toString()
    return request(`/api/admin/announcements${qs ? `?${qs}` : ''}`)
  },
  createAnnouncement(data) {
    return request('/api/admin/announcements', { method: 'POST', body: JSON.stringify(data) })
  },
  updateAnnouncement(id, data) {
    return request(`/api/admin/announcements/${id}`, { method: 'PUT', body: JSON.stringify(data) })
  },
  deleteAnnouncement(id) {
    return request(`/api/admin/announcements/${id}`, { method: 'DELETE' })
  },

  // 2. 意见反馈
  listFeedbacks(params = {}) {
    const q = new URLSearchParams()
    if (params.username) q.set('username', params.username)
    if (params.status && params.status !== 'ALL') q.set('status', params.status)
    const qs = q.toString()
    return request(`/api/admin/feedbacks${qs ? `?${qs}` : ''}`)
  },
  replyFeedback(id, data) {
    return request(`/api/admin/feedbacks/${id}/reply`, { method: 'POST', body: JSON.stringify(data) })
  },
  deleteFeedback(id) {
    return request(`/api/admin/feedbacks/${id}`, { method: 'DELETE' })
  },
  batchDeleteFeedbacks(ids) {
    return request('/api/admin/feedbacks/batch-delete', { method: 'POST', body: JSON.stringify({ ids }) })
  },

  // 3. 操作日志
  listOperationLogs(params = {}) {
    const q = new URLSearchParams()
    if (params.module && params.module !== 'ALL') q.set('module', params.module)
    if (params.username) q.set('username', params.username)
    if (params.keyword) q.set('keyword', params.keyword)
    if (params.limit) q.set('limit', String(params.limit))
    const qs = q.toString()
    return request(`/api/admin/operation-logs${qs ? `?${qs}` : ''}`)
  },

  // 4. 健康记录与健康标准
  listHealthRecords(params = {}) {
    const q = new URLSearchParams()
    if (params.keyword) q.set('keyword', params.keyword)
    if (params.userId) q.set('userId', String(params.userId))
    if (params.startDate) q.set('startDate', params.startDate)
    if (params.endDate) q.set('endDate', params.endDate)
    const qs = q.toString()
    return request(`/api/admin/health-records${qs ? `?${qs}` : ''}`)
  },
  deleteHealthRecord(id) {
    return request(`/api/admin/health-records/${id}`, { method: 'DELETE' })
  },
  batchDeleteHealthRecords(ids) {
    return request('/api/admin/health-records/batch-delete', { method: 'POST', body: JSON.stringify({ ids }) })
  },
  listHealthStandards() {
    return request('/api/admin/health-standards')
  },
  updateHealthStandard(key, data) {
    return request(`/api/admin/health-standards/${encodeURIComponent(key)}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },

  // 5. 收支分类
  listLedgerCategories(params = {}) {
    const q = new URLSearchParams()
    if (params.keyword) q.set('keyword', params.keyword)
    if (params.direction && params.direction !== 'ALL') q.set('direction', params.direction)
    const qs = q.toString()
    return request(`/api/admin/ledger-categories${qs ? `?${qs}` : ''}`)
  },
  createLedgerCategory(data) {
    return request('/api/admin/ledger-categories', { method: 'POST', body: JSON.stringify(data) })
  },
  updateLedgerCategory(id, data) {
    return request(`/api/admin/ledger-categories/${id}`, { method: 'PUT', body: JSON.stringify(data) })
  },
  batchDeleteLedgerCategories(ids) {
    return request('/api/admin/ledger-categories/batch-delete', { method: 'POST', body: JSON.stringify({ ids }) })
  },

  // 6. 习惯模板
  listHabitTemplates(keyword = '') {
    const qs = keyword ? `?keyword=${encodeURIComponent(keyword)}` : ''
    return request(`/api/admin/habit-templates${qs}`)
  },
  createHabitTemplate(data) {
    return request('/api/admin/habit-templates', { method: 'POST', body: JSON.stringify(data) })
  },
  updateHabitTemplate(id, data) {
    return request(`/api/admin/habit-templates/${id}`, { method: 'PUT', body: JSON.stringify(data) })
  },
  deleteHabitTemplate(id) {
    return request(`/api/admin/habit-templates/${id}`, { method: 'DELETE' })
  },

  // 7. 数据分析看板
  getUserAnalytics(days = 14) {
    return request(`/api/admin/analytics/users?days=${days}`)
  },
  getModuleAnalytics(range = '30d') {
    return request(`/api/admin/analytics/modules?range=${encodeURIComponent(range)}`)
  },
  getHealthAnalytics(days = 14) {
    return request(`/api/admin/analytics/health?days=${days}`)
  },

  // 8. 智能联动规则与执行日志
  listRules() {
    return request('/api/admin/rules')
  },
  updateRule(ruleKey, data) {
    return request(`/api/admin/rules/${encodeURIComponent(ruleKey)}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  runPatrol() {
    return request('/api/admin/rules/patrol', { method: 'POST' })
  },
  listRuleLogs() {
    return request('/api/admin/rule-logs')
  },
}

export const portalApi = {
  listAnnouncements() {
    return request('/api/portal/announcements')
  },
  listMyFeedbacks() {
    return request('/api/portal/feedbacks')
  },
  submitFeedback(data) {
    return request('/api/portal/feedbacks', { method: 'POST', body: JSON.stringify(data) })
  },
  listHabitTemplates() {
    return request('/api/portal/habit-templates')
  },
}
