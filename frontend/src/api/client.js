/**
 * AnchorOS V2 前端统一 API 请求封装。
 * 开发模式通过 Vite 代理转发到 Spring Boot (http://localhost:8080)。
 */

import { resolveApiUrl } from '../utils/mobile'

export const AUTH_TOKEN_KEY = 'anchoros-token'

export function getAuthToken() {
  try {
    return localStorage.getItem(AUTH_TOKEN_KEY) || ''
  } catch {
    return ''
  }
}

export function setAuthToken(token) {
  try {
    if (token) localStorage.setItem(AUTH_TOKEN_KEY, token)
    else localStorage.removeItem(AUTH_TOKEN_KEY)
  } catch {}
}

export async function request(path, options = {}) {
  const token = getAuthToken()
  const authHeader = token ? { Authorization: `Bearer ${token}` } : {}
  const res = await fetch(resolveApiUrl(path), {
    ...options,
    headers: {
      'Content-Type': 'application/json',
      ...authHeader,
      ...(options.headers || {}),
    },
  })

  let payload = null
  try {
    payload = await res.json()
  } catch {
    throw new Error(`接口响应异常 (HTTP ${res.status})`)
  }

  if (res.status === 401) {
    if (token) setAuthToken('')
    window.dispatchEvent(new CustomEvent('anchoros:auth-required', { detail: payload?.message || '请先登录' }))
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
  completeTaskPomodoro(id) {
    return request(`/api/mainline/tasks/${id}/pomodoro`, {
      method: 'PATCH',
    })
  },
  deleteFocusTask(id) {
    return request(`/api/mainline/tasks/${id}`, {
      method: 'DELETE',
    })
  },

  // 阶段里程碑
  listMilestones() {
    return request('/api/mainline/milestones')
  },
  addMilestoneStep(milestoneId, text) {
    return request(`/api/mainline/milestones/${milestoneId}/steps`, {
      method: 'POST',
      body: JSON.stringify({ text }),
    })
  },
  toggleMilestoneStep(stepId) {
    return request(`/api/mainline/milestones/steps/${stepId}/toggle`, {
      method: 'PATCH',
    })
  },
  pushMilestoneStepToToday(stepId) {
    return request(`/api/mainline/milestones/steps/${stepId}/push-today`, {
      method: 'POST',
    })
  },

  // 思维域：想法停车场 & 知识沉淀卡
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
  evaluateThought(id, data) {
    return request(`/api/inbox/thoughts/${id}/evaluate`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  incubateThoughtToMilestone(id) {
    return request(`/api/inbox/thoughts/${id}/incubate-milestone`, {
      method: 'POST',
    })
  },
  convertThoughtToNote(id) {
    return request(`/api/inbox/thoughts/${id}/to-note`, {
      method: 'POST',
    })
  },
  deleteThought(id) {
    return request(`/api/inbox/thoughts/${id}`, {
      method: 'DELETE',
    })
  },
  listNotes() {
    return request('/api/inbox/notes')
  },
  createNote(data) {
    return request('/api/inbox/notes', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  updateNote(id, data) {
    return request(`/api/inbox/notes/${id}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  deleteNote(id) {
    return request(`/api/inbox/notes/${id}`, {
      method: 'DELETE',
    })
  },
  listLearningTopics() {
    return request('/api/inbox/learning')
  },
  createLearningTopic(data) {
    return request('/api/inbox/learning', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  updateLearningTopic(id, data) {
    return request(`/api/inbox/learning/${id}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  deleteLearningTopic(id) {
    return request(`/api/inbox/learning/${id}`, {
      method: 'DELETE',
    })
  },

  // 阶段主线插件：求职投递看板
  listJobs() {
    return request('/api/pipeline/jobs')
  },
  createJob(data) {
    return request('/api/pipeline/jobs', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  updateJob(id, data) {
    return request(`/api/pipeline/jobs/${id}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  updateJobStage(id, stage) {
    return request(`/api/pipeline/jobs/${id}/stage`, {
      method: 'PATCH',
      body: JSON.stringify({ stage }),
    })
  },
  pushJobNextStepToToday(id) {
    return request(`/api/pipeline/jobs/${id}/push-today`, {
      method: 'POST',
    })
  },
  deleteJob(id) {
    return request(`/api/pipeline/jobs/${id}`, {
      method: 'DELETE',
    })
  },

  // 生活域：7 天轻量习惯矩阵
  getHabitMatrix(days = 7) {
    return request(`/api/life/habits?days=${days}`)
  },
  createHabit(data) {
    return request('/api/life/habits', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  toggleHabitCheckin(habitId, date) {
    const q = date ? `?date=${encodeURIComponent(date)}` : ''
    return request(`/api/life/habits/${habitId}/toggle${q}`, {
      method: 'POST',
    })
  },
  deleteHabit(habitId) {
    return request(`/api/life/habits/${habitId}`, {
      method: 'DELETE',
    })
  },

  // 每日复盘与 14 天趋势
  listReviews() {
    return request('/api/reviews')
  },
  getReviewTrend(days = 14) {
    return request(`/api/reviews/trend?days=${days}`)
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

  // 通用本地附件上传（检查单、旅行照、封面等）
  async uploadFile(file) {
    const formData = new FormData()
    formData.append('file', file)
    const token = getAuthToken()
    const headers = token ? { Authorization: `Bearer ${token}` } : {}
    const res = await fetch(resolveApiUrl('/api/files/upload'), {
      method: 'POST',
      headers,
      body: formData,
    })
    let payload = null
    try {
      payload = await res.json()
    } catch {
      throw new Error(`上传响应异常 (HTTP ${res.status})`)
    }
    if (!res.ok || (payload && payload.code !== 0)) {
      throw new Error(payload?.message || `上传失败 (HTTP ${res.status})`)
    }
    return payload.data
  },

  // 健康域：个人基础健康卡、就医档案与运动记录
  getHealthProfile() {
    return request('/api/health/profile')
  },
  updateHealthProfile(data) {
    return request('/api/health/profile', {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  listMedicalRecords() {
    return request('/api/health/medical')
  },
  createMedicalRecord(data) {
    return request('/api/health/medical', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  updateMedicalRecord(id, data) {
    return request(`/api/health/medical/${id}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  deleteMedicalRecord(id) {
    return request(`/api/health/medical/${id}`, {
      method: 'DELETE',
    })
  },
  listWorkouts() {
    return request('/api/health/workouts')
  },
  createWorkout(data) {
    return request('/api/health/workouts', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  deleteWorkout(id) {
    return request(`/api/health/workouts/${id}`, {
      method: 'DELETE',
    })
  },

  // 生活与热爱：书影音馆 & 旅行计划与足迹
  listMediaItems() {
    return request('/api/life/media')
  },
  createMediaItem(data) {
    return request('/api/life/media', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  updateMediaItem(id, data) {
    return request(`/api/life/media/${id}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  deleteMediaItem(id) {
    return request(`/api/life/media/${id}`, {
      method: 'DELETE',
    })
  },
  listTravelTrips() {
    return request('/api/life/trips')
  },
  createTravelTrip(data) {
    return request('/api/life/trips', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  updateTravelTrip(id, data) {
    return request(`/api/life/trips/${id}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  deleteTravelTrip(id) {
    return request(`/api/life/trips/${id}`, {
      method: 'DELETE',
    })
  },

  // 财务域：月度资产快照与固定订阅
  listAssetSnapshots() {
    return request('/api/finance/snapshots')
  },
  saveAssetSnapshot(data) {
    return request('/api/finance/snapshots', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  deleteAssetSnapshot(id) {
    return request(`/api/finance/snapshots/${id}`, {
      method: 'DELETE',
    })
  },
  listSubscriptions() {
    return request('/api/finance/subscriptions')
  },
  createSubscription(data) {
    return request('/api/finance/subscriptions', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  updateSubscription(id, data) {
    return request(`/api/finance/subscriptions/${id}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  deleteSubscription(id) {
    return request(`/api/finance/subscriptions/${id}`, {
      method: 'DELETE',
    })
  },

  // 跨领域聚合：人生年鉴、近期提醒与全量 JSON 备份
  getLifeAlmanac(year) {
    const q = year ? `?year=${encodeURIComponent(year)}` : ''
    return request(`/api/reviews/almanac${q}`)
  },
  getReminders() {
    return request('/api/summary/reminders')
  },
  getBackupDownloadUrl() {
    return '/api/export/backup'
  },

  // V2.6: 长期病程 / 诊疗流水线
  listMedicalCases() {
    return request('/api/health/cases')
  },
  createMedicalCase(data) {
    return request('/api/health/cases', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  updateMedicalCase(id, data) {
    return request(`/api/health/cases/${id}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  updateMedicalCaseStage(id, stage) {
    return request(`/api/health/cases/${id}/stage`, {
      method: 'PATCH',
      body: JSON.stringify({ stage }),
    })
  },
  deleteMedicalCase(id) {
    return request(`/api/health/cases/${id}`, {
      method: 'DELETE',
    })
  },

  // V2.5: 结构化用药方案与每日服药打卡
  listMedications(date) {
    const q = date ? `?date=${encodeURIComponent(date)}` : ''
    return request(`/api/health/medications${q}`)
  },
  createMedication(data) {
    return request('/api/health/medications', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  updateMedication(id, data) {
    return request(`/api/health/medications/${id}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  deleteMedication(id) {
    return request(`/api/health/medications/${id}`, {
      method: 'DELETE',
    })
  },
  toggleMedicationDose(id, slot, date) {
    const params = new URLSearchParams()
    if (slot) params.set('slot', slot)
    if (date) params.set('date', date)
    return request(`/api/health/medications/${id}/toggle-dose?${params.toString()}`, {
      method: 'POST',
    })
  },

  // V2.5: 通用个人提醒与备忘中心
  listPersonalReminders() {
    return request('/api/reminders')
  },
  createPersonalReminder(data) {
    return request('/api/reminders', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  updatePersonalReminder(id, data) {
    return request(`/api/reminders/${id}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  completePersonalReminder(id) {
    return request(`/api/reminders/${id}/complete`, {
      method: 'POST',
    })
  },
  snoozePersonalReminder(id, days = 1) {
    return request(`/api/reminders/${id}/snooze?days=${days}`, {
      method: 'POST',
    })
  },
  togglePinReminder(id) {
    return request(`/api/reminders/${id}/pin`, {
      method: 'PATCH',
    })
  },
  deletePersonalReminder(id) {
    return request(`/api/reminders/${id}`, {
      method: 'DELETE',
    })
  },

  // V3.0: 个人管家（晨间简报、规则巡检与晚间自动收口）
  getButlerBriefing() {
    return request('/api/butler/briefing')
  },
  runButlerPatrol() {
    return request('/api/butler/patrol', {
      method: 'POST',
    })
  },
  dismissButlerAlert(id) {
    return request(`/api/butler/alerts/${id}/dismiss`, {
      method: 'POST',
    })
  },
  getEveningDraft() {
    return request('/api/butler/evening-draft')
  },

  // V3.1: 外部主动推送通道（飞书 Webhook + SMTP 邮件 + 可插拔扩展架构）
  listNotificationTypes() {
    return request('/api/butler/notifications/types')
  },
  listNotificationChannels() {
    return request('/api/butler/notifications/channels')
  },
  createNotificationChannel(data) {
    return request('/api/butler/notifications/channels', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  updateNotificationChannel(id, data) {
    return request(`/api/butler/notifications/channels/${id}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  deleteNotificationChannel(id) {
    return request(`/api/butler/notifications/channels/${id}`, {
      method: 'DELETE',
    })
  },
  testNotificationChannel(id, dryRun = false) {
    return request(`/api/butler/notifications/channels/${id}/test?dryRun=${dryRun}`, {
      method: 'POST',
    })
  },
  pushBriefingNow(dryRun = false) {
    return request(`/api/butler/notifications/briefing/push?dryRun=${dryRun}`, {
      method: 'POST',
    })
  },
  listNotificationLogs() {
    return request('/api/butler/notifications/logs')
  },

  // V3.2: 生活档案补全（证件/合同/保单到期管家 & 重要人脉备忘）
  listPersonalDocuments() {
    return request('/api/life/documents')
  },
  createPersonalDocument(data) {
    return request('/api/life/documents', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  updatePersonalDocument(id, data) {
    return request(`/api/life/documents/${id}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  deletePersonalDocument(id) {
    return request(`/api/life/documents/${id}`, {
      method: 'DELETE',
    })
  },
  listImportantPeople() {
    return request('/api/life/people')
  },
  createImportantPerson(data) {
    return request('/api/life/people', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  updateImportantPerson(id, data) {
    return request(`/api/life/people/${id}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  markPersonContacted(id) {
    return request(`/api/life/people/${id}/contacted`, {
      method: 'POST',
    })
  },
  deleteImportantPerson(id) {
    return request(`/api/life/people/${id}`, {
      method: 'DELETE',
    })
  },

  // V3.3: 一句话 AI 个人管家（对话问答 + 草稿确认落库 + OpenAI 兼容配置）
  getButlerAiConfig() {
    return request('/api/butler/ai/config')
  },
  saveButlerAiConfig(data) {
    return request('/api/butler/ai/config', {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  chatWithButler(message) {
    return request('/api/butler/ai/chat', {
      method: 'POST',
      body: JSON.stringify({ message }),
    })
  },
  executeButlerAction(type, payload) {
    return request('/api/butler/ai/execute', {
      method: 'POST',
      body: JSON.stringify({ type, payload }),
    })
  },

  // V3.8 Stage A: 番茄专注记录与时间分布、管家巡检规则配置与执行日志
  listFocusSessions(range = 'week') {
    return request(`/api/mainline/focus-sessions?range=${encodeURIComponent(range)}`)
  },
  createFocusSession(data) {
    return request('/api/mainline/focus-sessions', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  deleteFocusSession(id) {
    return request(`/api/mainline/focus-sessions/${id}`, {
      method: 'DELETE',
    })
  },
  listButlerRules() {
    return request('/api/butler/rules')
  },
  updateButlerRule(ruleKey, data) {
    return request(`/api/butler/rules/${encodeURIComponent(ruleKey)}`, {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  listButlerRuleLogs() {
    return request('/api/butler/rule-logs')
  },
}








