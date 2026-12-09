import { request } from './client'

export const stageBApi = {
  // B1: 日常轻量健康打卡与标准
  getDailyHealth(days = 7) {
    return request(`/api/health/daily?days=${days}`)
  },
  upsertDailyHealth(data) {
    return request('/api/health/daily', {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  deleteDailyHealth(id) {
    return request(`/api/health/daily/${id}`, { method: 'DELETE' })
  },
  updateHealthStandard(key, targetValue) {
    return request(`/api/health/daily/standards/${encodeURIComponent(key)}`, {
      method: 'PUT',
      body: JSON.stringify({ targetValue }),
    })
  },

  // B2: 多目标并行管理
  listGoals(status = 'ALL') {
    return request(`/api/goals?status=${encodeURIComponent(status)}`)
  },
  createGoal(data) {
    return request('/api/goals', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  updateGoal(id, data) {
    return request(`/api/goals/${id}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  deleteGoal(id) {
    return request(`/api/goals/${id}`, { method: 'DELETE' })
  },
  addGoalTask(goalId, data) {
    return request(`/api/goals/${goalId}/tasks`, {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  updateGoalTaskStatus(taskId, status) {
    return request(`/api/goals/tasks/${taskId}/status`, {
      method: 'PATCH',
      body: JSON.stringify({ status }),
    })
  },
  deleteGoalTask(taskId) {
    return request(`/api/goals/tasks/${taskId}`, { method: 'DELETE' })
  },

  // B3: 物品清单 / 借还记录 / 图文日记
  listItems(keyword = '') {
    const q = keyword ? `?keyword=${encodeURIComponent(keyword)}` : ''
    return request(`/api/life/items${q}`)
  },
  createItem(data) {
    return request('/api/life/items', { method: 'POST', body: JSON.stringify(data) })
  },
  updateItem(id, data) {
    return request(`/api/life/items/${id}`, { method: 'PUT', body: JSON.stringify(data) })
  },
  deleteItem(id) {
    return request(`/api/life/items/${id}`, { method: 'DELETE' })
  },

  listLoans(status = 'ALL') {
    return request(`/api/life/loans?status=${encodeURIComponent(status)}`)
  },
  createLoan(data) {
    return request('/api/life/loans', { method: 'POST', body: JSON.stringify(data) })
  },
  returnLoan(id) {
    return request(`/api/life/loans/${id}/return`, { method: 'POST' })
  },
  deleteLoan(id) {
    return request(`/api/life/loans/${id}`, { method: 'DELETE' })
  },

  listDiaries() {
    return request('/api/life/diaries')
  },
  createDiary(data) {
    return request('/api/life/diaries', { method: 'POST', body: JSON.stringify(data) })
  },
  updateDiary(id, data) {
    return request(`/api/life/diaries/${id}`, { method: 'PUT', body: JSON.stringify(data) })
  },
  deleteDiary(id) {
    return request(`/api/life/diaries/${id}`, { method: 'DELETE' })
  },
}
