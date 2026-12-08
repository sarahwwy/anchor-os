/**
 * AnchorOS 前端统一 API 请求封装。
 * 开发模式通过 Vite 代理转发到 Spring Boot (http://localhost:8080)。
 */

async function request(path, options = {}) {
  const res = await fetch(path, {
    headers: {
      'Content-Type': 'application/json',
      ...(options.headers || {}),
    },
    ...options,
  })

  let payload = null
  try {
    payload = await res.json()
  } catch {
    throw new Error(`接口响应异常 (HTTP ${res.status})`)
  }

  if (!res.ok || (payload && payload.code !== 0)) {
    throw new Error(payload?.message || `请求失败 (HTTP ${res.status})`)
  }
  return payload.data
}

export const api = {
  // 概览统计
  getSummary() {
    return request('/api/summary')
  },

  // 主线与今日聚焦
  getMainlineGoal() {
    return request('/api/mainline/goal')
  },
  updateMainlineGoal(data) {
    return request('/api/mainline/goal', {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  listFocusTasks(date) {
    const q = date ? `?date=${encodeURIComponent(date)}` : ''
    return request(`/api/mainline/tasks${q}`)
  },
  createFocusTask(data) {
    return request('/api/mainline/tasks', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  toggleFocusTask(id) {
    return request(`/api/mainline/tasks/${id}/toggle`, {
      method: 'PATCH',
    })
  },
  deleteFocusTask(id) {
    return request(`/api/mainline/tasks/${id}`, {
      method: 'DELETE',
    })
  },

  // 思维倾倒箱
  listThoughts({ status, category } = {}) {
    const params = new URLSearchParams()
    if (status) params.set('status', status)
    if (category) params.set('category', category)
    const qs = params.toString()
    return request(`/api/inbox/thoughts${qs ? `?${qs}` : ''}`)
  },
  createThought(data) {
    return request('/api/inbox/thoughts', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  updateThoughtStatus(id, status) {
    return request(`/api/inbox/thoughts/${id}/status`, {
      method: 'PATCH',
      body: JSON.stringify({ status }),
    })
  },
  promoteThought(id) {
    return request(`/api/inbox/thoughts/${id}/promote`, {
      method: 'POST',
    })
  },
  deleteThought(id) {
    return request(`/api/inbox/thoughts/${id}`, {
      method: 'DELETE',
    })
  },

  // 每日复盘
  listReviews() {
    return request('/api/reviews')
  },
  getReviewByDate(date) {
    const q = date ? `?date=${encodeURIComponent(date)}` : ''
    return request(`/api/reviews/by-date${q}`)
  },
  saveReview(data) {
    return request('/api/reviews', {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
}
