<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { api } from './api/client'
import HubView from './components/HubView.vue'
import WorkView from './components/WorkView.vue'
import MindView from './components/MindView.vue'
import PipelineView from './components/PipelineView.vue'
import LifeView from './components/LifeView.vue'
import ReviewView from './components/ReviewView.vue'

// ==================== Navigation & Shell UI State ====================
const activeView = ref('hub')
const sidebarCollapsed = ref(false)
const mobileNavOpen = ref(false)
const loading = ref(true)

// Theme (light/dark) + Accent (blue/warm)
const theme = ref('light')
const accent = ref('blue')

// Core Domain Data
const summary = ref({
  mainlineDays: 1,
  todayTotalTasks: 0,
  todayDoneTasks: 0,
  parkedThoughts: 0,
  totalReviews: 0,
  milestoneDoneSteps: 0,
  milestoneTotalSteps: 0,
  milestonePercent: 0,
  totalNotes: 0,
  todayHabitsDone: 0,
  totalHabits: 0,
  totalJobs: 0,
  interviewingJobs: 0,
  offerJobs: 0,
})

const goal = ref({ title: '', description: '', startDate: '', targetDate: '' })
const tasks = ref([])
const milestones = ref([])
const thoughts = ref([])
const notes = ref([])
const jobs = ref([])
const habitMatrix = ref({ dates: [], habits: [] })
const todayReview = ref(null)
const recentReviews = ref([])
const trendPoints = ref([])

// Pomodoro Timer State
const timer = reactive({
  taskId: null,
  total: 25 * 60,
  left: 25 * 60,
  running: false,
})
let timerHandle = null

// Native Dialog Refs
const cmdDialogRef = ref(null)
const goalDialogRef = ref(null)

// Command Modal State
const cmdTab = ref('thought')
const cmdThoughtText = ref('')
const cmdThoughtCat = ref('IDEA')
const cmdTaskTitle = ref('')
const cmdTaskNote = ref('')

// Edit Goal Modal State
const goalForm = ref({ title: '', description: '', startDate: '', targetDate: '' })

// Toast State
const toast = ref({ show: false, message: '', isError: false })
let toastTimer = null

const viewTitles = {
  hub: '今日中枢',
  work: '主线拆解',
  mind: '想法与知识',
  life: '生活节律',
  review: '每日复盘',
  pipeline: '求职投递看板',
}

const todayDateLabel = computed(() => {
  const d = new Date()
  const weeks = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
  return `${d.getMonth() + 1}月${d.getDate()}日 · ${weeks[d.getDay()]}`
})

const timerDisplay = computed(() => {
  const m = Math.floor(timer.left / 60)
  const s = timer.left % 60
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
})

const activeTimerTaskTitle = computed(() => {
  const t = tasks.value.find((x) => x.id === timer.taskId)
  return t ? t.title : '自由专注'
})

const showSidebarTimer = computed(() => timer.running || timer.left < timer.total)

function notify(message, isError = false) {
  toast.value = { show: true, message, isError }
  if (toastTimer) clearTimeout(toastTimer)
  toastTimer = setTimeout(() => {
    toast.value.show = false
  }, 2500)
}

// ==================== Theme & Accent Persistence ====================
function applyTheme(next) {
  const resolved = next === 'dark' ? 'dark' : 'light'
  theme.value = resolved
  const meta = document.querySelector('meta[name="color-scheme"]')
  if (meta) meta.content = resolved
}

function toggleTheme() {
  const next = theme.value === 'dark' ? 'light' : 'dark'
  try {
    localStorage.setItem('anchoros-theme', next)
  } catch {}
  applyTheme(next)
  notify(next === 'dark' ? '已切换至深色模式' : '已切换至极简白浅色模式')
}

function setAccent(next) {
  const resolved = next === 'warm' ? 'warm' : 'blue'
  accent.value = resolved
  try {
    localStorage.setItem('anchoros-accent', resolved)
  } catch {}
  notify(resolved === 'warm' ? '已切换至暖煦橙主色' : '已切换至清朗蓝主色')
}

// ==================== Navigation ====================
function switchView(view) {
  activeView.value = view
  mobileNavOpen.value = false
}

// ==================== Data Fetching ====================
async function refreshSummary() {
  summary.value = await api.getSummary()
}

async function loadAll() {
  loading.value = true
  try {
    const [
      summaryData,
      goalData,
      taskData,
      milestoneData,
      thoughtData,
      noteData,
      jobData,
      habitData,
      todayRevData,
      recentRevData,
      trendData,
    ] = await Promise.all([
      api.getSummary(),
      api.getMainlineGoal(),
      api.listFocusTasks(),
      api.listMilestones(),
      api.listThoughts(),
      api.listNotes(),
      api.listJobs(),
      api.getHabitMatrix(7),
      api.getReviewByDate(),
      api.listReviews(),
      api.getReviewTrend(14),
    ])

    summary.value = summaryData
    goal.value = goalData
    tasks.value = taskData
    milestones.value = milestoneData
    thoughts.value = thoughtData
    notes.value = noteData
    jobs.value = jobData
    habitMatrix.value = habitData
    todayReview.value = todayRevData
    recentReviews.value = recentRevData
    trendPoints.value = trendData

    if (!timer.taskId && tasks.value.length > 0) {
      const firstTodo = tasks.value.find((t) => t.status === 'TODO')
      timer.taskId = firstTodo ? firstTodo.id : tasks.value[0].id
    }
  } catch (err) {
    notify(err.message || '连接后端服务失败，请确认 Spring Boot 已启动', true)
  } finally {
    loading.value = false
  }
}

// ==================== Pomodoro Timer ====================
function stopTimerInterval() {
  if (timerHandle) {
    clearInterval(timerHandle)
    timerHandle = null
  }
  timer.running = false
}

function handleFocusTask(taskId) {
  if (timer.taskId !== taskId) {
    stopTimerInterval()
    timer.taskId = taskId
    timer.left = timer.total
  }
  if (!timer.running) {
    handleToggleTimer(taskId)
  }
}

function handleToggleTimer(fallbackTaskId = null) {
  if (!timer.taskId && fallbackTaskId) {
    timer.taskId = fallbackTaskId
  }
  if (timer.running) {
    stopTimerInterval()
    return
  }
  timer.running = true
  timerHandle = setInterval(async () => {
    if (timer.left > 0) {
      timer.left--
    } else {
      stopTimerInterval()
      timer.left = timer.total
      if (timer.taskId) {
        try {
          await api.completeTaskPomodoro(timer.taskId)
          tasks.value = await api.listFocusTasks()
        } catch {}
      }
      notify('完成 1 个专注周期，起身活动 5 分钟吧')
    }
  }, 1000)
}

function handleResetTimer() {
  stopTimerInterval()
  timer.left = timer.total
}

// ==================== Goal & Mainline Handlers ====================
function openGoalModal() {
  goalForm.value = {
    title: goal.value.title || '',
    description: goal.value.description || '',
    startDate: goal.value.startDate || '',
    targetDate: goal.value.targetDate || '',
  }
  goalDialogRef.value?.showModal()
}

async function saveGoal() {
  if (!goalForm.value.title.trim()) return
  try {
    goal.value = await api.updateMainlineGoal({
      title: goalForm.value.title,
      description: goalForm.value.description,
      startDate: goalForm.value.startDate || null,
      targetDate: goalForm.value.targetDate || null,
    })
    goalDialogRef.value?.close()
    await refreshSummary()
    notify('主线目标已更新')
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleCreateTask(payload) {
  try {
    await api.createFocusTask(payload)
    tasks.value = await api.listFocusTasks()
    await refreshSummary()
    notify('已加入今日聚焦')
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleToggleTask(id) {
  try {
    await api.toggleFocusTask(id)
    const [taskData, trendData] = await Promise.all([api.listFocusTasks(), api.getReviewTrend(14)])
    tasks.value = taskData
    trendPoints.value = trendData
    await refreshSummary()
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleDeleteTask(id) {
  try {
    await api.deleteFocusTask(id)
    tasks.value = await api.listFocusTasks()
    await refreshSummary()
    notify('已移除任务')
  } catch (err) {
    notify(err.message, true)
  }
}

// ==================== Milestones Handlers ====================
async function handleAddStep({ milestoneId, text }) {
  try {
    await api.addMilestoneStep(milestoneId, text)
    milestones.value = await api.listMilestones()
    await refreshSummary()
    notify('已追加拆解步骤')
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleToggleStep(stepId) {
  try {
    await api.toggleMilestoneStep(stepId)
    milestones.value = await api.listMilestones()
    await refreshSummary()
  } catch (err) {
    notify(err.message, true)
  }
}

async function handlePushStepToday(stepId) {
  try {
    await api.pushMilestoneStepToToday(stepId)
    tasks.value = await api.listFocusTasks()
    await refreshSummary()
    notify('已推入今日聚焦任务')
  } catch (err) {
    notify(err.message, true)
  }
}

// ==================== Mind (Thoughts & Notes) Handlers ====================
async function handleCreateThought(payload) {
  try {
    await api.createThought(payload)
    thoughts.value = await api.listThoughts()
    await refreshSummary()
    notify('已存入想法停车场')
  } catch (err) {
    notify(err.message, true)
  }
}

async function handlePromoteThought(id) {
  try {
    await api.promoteThought(id)
    const [thData, taskData] = await Promise.all([api.listThoughts(), api.listFocusTasks()])
    thoughts.value = thData
    tasks.value = taskData
    await refreshSummary()
    notify('已转为今日聚焦任务')
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleConvertThoughtToNote(id) {
  try {
    await api.convertThoughtToNote(id)
    const [thData, noteData] = await Promise.all([api.listThoughts(), api.listNotes()])
    thoughts.value = thData
    notes.value = noteData
    await refreshSummary()
    notify('已沉淀为知识卡片')
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleUpdateThoughtStatus({ id, status }) {
  try {
    await api.updateThoughtStatus(id, status)
    thoughts.value = await api.listThoughts()
    await refreshSummary()
    notify(status === 'DROPPED' ? '已放下该条想法' : '已更新想法状态')
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleDeleteThought(id) {
  try {
    await api.deleteThought(id)
    thoughts.value = await api.listThoughts()
    await refreshSummary()
    notify('已删除')
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleCreateNote(payload) {
  try {
    await api.createNote(payload)
    notes.value = await api.listNotes()
    await refreshSummary()
    notify('知识卡片已创建')
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleUpdateNote({ id, ...payload }) {
  try {
    await api.updateNote(id, payload)
    notes.value = await api.listNotes()
    notify('知识卡片已保存')
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleDeleteNote(id) {
  try {
    await api.deleteNote(id)
    notes.value = await api.listNotes()
    await refreshSummary()
    notify('已删除知识卡片')
  } catch (err) {
    notify(err.message, true)
  }
}

// ==================== Pipeline (Jobs) Handlers ====================
async function handleCreateJob(payload) {
  try {
    await api.createJob(payload)
    jobs.value = await api.listJobs()
    await refreshSummary()
    notify('已记录新投递岗位')
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleUpdateJob({ id, ...payload }) {
  try {
    await api.updateJob(id, payload)
    jobs.value = await api.listJobs()
    await refreshSummary()
    notify('岗位信息已保存')
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleUpdateJobStage({ id, stage }) {
  try {
    await api.updateJobStage(id, stage)
    jobs.value = await api.listJobs()
    await refreshSummary()
    notify('岗位阶段已更新')
  } catch (err) {
    notify(err.message, true)
  }
}

async function handlePushJobToday(id) {
  try {
    await api.pushJobNextStepToToday(id)
    tasks.value = await api.listFocusTasks()
    await refreshSummary()
    notify('已推送下一步至今日聚焦')
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleDeleteJob(id) {
  try {
    await api.deleteJob(id)
    jobs.value = await api.listJobs()
    await refreshSummary()
    notify('已删除岗位记录')
  } catch (err) {
    notify(err.message, true)
  }
}

// ==================== Life (Habits) Handlers ====================
async function handleCreateHabit(payload) {
  try {
    await api.createHabit(payload)
    habitMatrix.value = await api.getHabitMatrix(7)
    await refreshSummary()
    notify('已新增生活习惯')
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleToggleHabit({ habitId, date }) {
  try {
    await api.toggleHabitCheckin(habitId, date)
    habitMatrix.value = await api.getHabitMatrix(7)
    await refreshSummary()
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleDeleteHabit(habitId) {
  try {
    await api.deleteHabit(habitId)
    habitMatrix.value = await api.getHabitMatrix(7)
    await refreshSummary()
    notify('已删除习惯项')
  } catch (err) {
    notify(err.message, true)
  }
}

// ==================== Review Handlers ====================
async function handleQuickEnergy(level) {
  try {
    todayReview.value = await api.saveReview({
      energyLevel: level,
      progressNote: todayReview.value?.progressNote || '',
      distractionNote: todayReview.value?.distractionNote || '',
    })
    const [revData, trendData] = await Promise.all([api.listReviews(), api.getReviewTrend(14)])
    recentReviews.value = revData
    trendPoints.value = trendData
    await refreshSummary()
    notify(`今日精力已记录为 ${level} / 5`)
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleSaveReview(payload) {
  try {
    todayReview.value = await api.saveReview(payload)
    const [revData, trendData] = await Promise.all([api.listReviews(), api.getReviewTrend(14)])
    recentReviews.value = revData
    trendPoints.value = trendData
    await refreshSummary()
    notify('今日复盘已保存')
  } catch (err) {
    notify(err.message, true)
  }
}

// ==================== Command Modal (⌘K) ====================
function openCmdModal(tab = 'thought') {
  cmdTab.value = tab
  cmdDialogRef.value?.showModal()
}

async function submitCmdThought() {
  const content = cmdThoughtText.value.trim()
  if (!content) return
  await handleCreateThought({ content, category: cmdThoughtCat.value })
  cmdThoughtText.value = ''
  cmdDialogRef.value?.close()
}

async function submitCmdTask() {
  const title = cmdTaskTitle.value.trim()
  if (!title) return
  await handleCreateTask({ title, notes: cmdTaskNote.value.trim(), originLabel: '快捷新建' })
  cmdTaskTitle.value = ''
  cmdTaskNote.value = ''
  cmdDialogRef.value?.close()
}

function jumpFromCmd(view) {
  cmdDialogRef.value?.close()
  switchView(view)
}

// Global Shortcuts + Native Dialog light-dismiss fallback (Modern Web Guidance)
function onGlobalKeydown(e) {
  if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'k') {
    e.preventDefault()
    if (cmdDialogRef.value?.open) cmdDialogRef.value.close()
    else openCmdModal('thought')
  }
}

function setupLightDismissFallback() {
  if ('closedBy' in HTMLDialogElement.prototype) return
  const outside = (e, dialog) => {
    const r = dialog.getBoundingClientRect()
    return e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom
  }
  document.addEventListener('pointerdown', (e) => {
    const dlg = e.target?.closest?.('dialog[closedby="any"]')
    if (dlg) dlg.dataset.downOut = String(outside(e, dlg))
  })
  document.addEventListener('pointerup', (e) => {
    const dlg = e.target?.closest?.('dialog[closedby="any"]')
    if (dlg && dlg.dataset.downOut === 'true' && outside(e, dlg)) {
      dlg.close()
    }
  })
}

onMounted(() => {
  try {
    applyTheme(localStorage.getItem('anchoros-theme') || 'light')
    accent.value = localStorage.getItem('anchoros-accent') === 'warm' ? 'warm' : 'blue'
  } catch {
    applyTheme('light')
    accent.value = 'blue'
  }
  setupLightDismissFallback()
  window.addEventListener('keydown', onGlobalKeydown)
  loadAll()
})

onBeforeUnmount(() => {
  stopTimerInterval()
  window.removeEventListener('keydown', onGlobalKeydown)
})
</script>

<template>
  <div class="aos-app" :data-theme="theme" :data-accent="accent">
    <!-- 移动端抽屉遮罩 -->
    <div v-if="mobileNavOpen" class="mobile-mask" @click="mobileNavOpen = false"></div>

    <!-- 左侧可折叠域导航 -->
    <aside class="sidebar" :class="{ collapsed: sidebarCollapsed, open: mobileNavOpen }" aria-label="主导航">
      <div class="sidebar-brand">
        <div class="brand-left">
          <div class="brand-logo" aria-hidden="true">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.3" stroke-linecap="round" stroke-linejoin="round">
              <circle cx="12" cy="5" r="2.4" />
              <line x1="12" y1="7.4" x2="12" y2="21" />
              <path d="M5 13H2a10 10 0 0 0 20 0h-3" />
            </svg>
          </div>
          <div class="sb-hide brand-title">
            <span>AnchorOS</span>
            <span class="brand-pill">锚点</span>
          </div>
        </div>

        <button
          type="button"
          class="desktop-only btn btn-ghost btn-icon"
          title="收起 / 展开侧栏"
          aria-label="收起或展开侧栏"
          @click="sidebarCollapsed = !sidebarCollapsed"
        >
          <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <rect x="3" y="3" width="18" height="18" rx="2" />
            <line x1="9" y1="3" x2="9" y2="21" />
          </svg>
        </button>
        <button
          type="button"
          class="mobile-only btn btn-ghost btn-icon"
          aria-label="关闭导航"
          @click="mobileNavOpen = false"
        >
          ✕
        </button>
      </div>

      <nav class="sidebar-nav">
        <div class="nav-group">
          <button
            id="nav-hub"
            type="button"
            class="nav-btn"
            :class="{ active: activeView === 'hub' }"
            title="今日中枢"
            @click="switchView('hub')"
          >
            <span class="nav-btn-left">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">
                <rect x="3" y="3" width="7" height="8" rx="1.5" />
                <rect x="14" y="3" width="7" height="5" rx="1.5" />
                <rect x="14" y="12" width="7" height="9" rx="1.5" />
                <rect x="3" y="15" width="7" height="6" rx="1.5" />
              </svg>
              <span class="sb-hide">今日中枢</span>
            </span>
            <span class="sb-hide nav-badge tnum">{{ summary.todayDoneTasks }}/{{ summary.todayTotalTasks }}</span>
          </button>
        </div>

        <div class="nav-group">
          <div class="sb-hide nav-group-label">核心域</div>

          <button
            id="nav-work"
            type="button"
            class="nav-btn"
            :class="{ active: activeView === 'work' }"
            title="主线拆解"
            @click="switchView('work')"
          >
            <span class="nav-btn-left">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">
                <circle cx="12" cy="12" r="9" />
                <circle cx="12" cy="12" r="4" />
                <line x1="12" y1="3" x2="12" y2="5.5" />
              </svg>
              <span class="sb-hide">主线拆解</span>
            </span>
            <span class="sb-hide nav-badge tnum">{{ summary.milestonePercent }}%</span>
          </button>

          <button
            id="nav-mind"
            type="button"
            class="nav-btn"
            :class="{ active: activeView === 'mind' }"
            title="想法与知识"
            @click="switchView('mind')"
          >
            <span class="nav-btn-left">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">
                <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z" />
              </svg>
              <span class="sb-hide">想法与知识</span>
            </span>
            <span class="sb-hide nav-badge-amber tnum">{{ summary.parkedThoughts }}</span>
          </button>

          <button
            id="nav-life"
            type="button"
            class="nav-btn"
            :class="{ active: activeView === 'life' }"
            title="生活节律"
            @click="switchView('life')"
          >
            <span class="nav-btn-left">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">
                <path d="M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z" />
                <path d="M12 7v5l3 2" />
              </svg>
              <span class="sb-hide">生活节律</span>
            </span>
            <span class="sb-hide nav-badge tnum">{{ summary.todayHabitsDone }}/{{ summary.totalHabits }}</span>
          </button>

          <button
            id="nav-review"
            type="button"
            class="nav-btn"
            :class="{ active: activeView === 'review' }"
            title="每日复盘"
            @click="switchView('review')"
          >
            <span class="nav-btn-left">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">
                <path d="M3 3v18h18" />
                <path d="m7 15 4-4 4 3 5-6" />
              </svg>
              <span class="sb-hide">每日复盘</span>
            </span>
            <span class="sb-hide nav-badge tnum">14天</span>
          </button>
        </div>

        <div class="nav-group">
          <div class="sb-hide nav-group-label">阶段插件</div>

          <button
            id="nav-pipeline"
            type="button"
            class="nav-btn"
            :class="{ active: activeView === 'pipeline' }"
            title="求职投递看板"
            @click="switchView('pipeline')"
          >
            <span class="nav-btn-left">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">
                <rect x="3" y="4" width="18" height="16" rx="2" />
                <line x1="9" y1="4" x2="9" y2="20" />
                <line x1="15" y1="4" x2="15" y2="20" />
              </svg>
              <span class="sb-hide">求职投递看板</span>
            </span>
            <span class="sb-hide nav-badge tnum">{{ summary.totalJobs }}</span>
          </button>
        </div>
      </nav>

      <!-- 侧栏实时番茄钟停靠条 -->
      <div v-if="showSidebarTimer" class="sb-hide sidebar-timer">
        <div class="flex-between" style="font-size: 12px; margin-bottom: 4px">
          <span style="color: var(--brand-ink); font-weight: 600">番茄专注中</span>
          <span class="tnum" style="font-weight: 600">{{ timerDisplay }}</span>
        </div>
        <div
          class="secondary"
          style="font-size: 12px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; margin-bottom: 8px"
        >
          {{ activeTimerTaskTitle }}
        </div>
        <div class="flex-row" style="gap: 6px">
          <button type="button" class="btn btn-primary btn-sm" style="flex: 1" @click="handleToggleTimer()">
            {{ timer.running ? '暂停' : '继续' }}
          </button>
          <button type="button" class="btn btn-default btn-sm" @click="switchView('hub')">查看</button>
        </div>
      </div>

      <div class="sidebar-footer">
        <div class="flex-row" style="min-width: 0; padding: 0 4px">
          <div class="user-avatar">A</div>
          <div class="sb-hide" style="min-width: 0">
            <div style="font-size: 12.5px; font-weight: 500">个人工作空间</div>
            <div class="muted tnum" style="font-size: 12px">主线第 {{ summary.mainlineDays }} 天</div>
          </div>
        </div>
      </div>
    </aside>

    <!-- 主内容区 -->
    <div class="main-shell">
      <header class="topbar">
        <div class="topbar-left">
          <button
            type="button"
            class="mobile-only btn btn-ghost btn-icon"
            aria-label="打开菜单"
            @click="mobileNavOpen = true"
          >
            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
              <line x1="3" y1="6" x2="21" y2="6" />
              <line x1="3" y1="12" x2="21" y2="12" />
              <line x1="3" y1="18" x2="21" y2="18" />
            </svg>
          </button>
          <h1 class="topbar-title">{{ viewTitles[activeView] || 'AnchorOS' }}</h1>
          <span class="topbar-date hide-sm">{{ todayDateLabel }}</span>
        </div>

        <button type="button" class="cmd-trigger" @click="openCmdModal('thought')">
          <span class="flex-row" style="gap: 8px; overflow: hidden">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
              <circle cx="11" cy="11" r="7" />
              <line x1="21" y1="21" x2="16.65" y2="16.65" />
            </svg>
            <span style="overflow: hidden; text-overflow: ellipsis; white-space: nowrap">
              快速停放想法、新建任务或跳转视图...
            </span>
          </span>
          <kbd class="cmd-kbd">⌘K</kbd>
        </button>

        <div class="topbar-right">
          <!-- 清朗蓝 / 暖煦橙 主色切换 -->
          <div class="accent-switch" role="radiogroup" aria-label="切换主题主色">
            <button
              id="accent-blue-btn"
              type="button"
              class="accent-opt"
              :class="{ active: accent === 'blue' }"
              :aria-checked="String(accent === 'blue')"
              title="清朗蓝主色"
              @click="setAccent('blue')"
            >
              <span class="accent-dot" style="background: #245bdb"></span>
              <span class="hide-sm">清朗蓝</span>
            </button>
            <button
              id="accent-warm-btn"
              type="button"
              class="accent-opt"
              :class="{ active: accent === 'warm' }"
              :aria-checked="String(accent === 'warm')"
              title="暖煦橙主色"
              @click="setAccent('warm')"
            >
              <span class="accent-dot" style="background: #c85a19"></span>
              <span class="hide-sm">暖煦橙</span>
            </button>
          </div>

          <!-- 浅色 / 深色切换 -->
          <button
            id="theme-toggle-btn"
            type="button"
            class="btn btn-default btn-icon"
            title="切换浅色 / 深色外观"
            aria-label="切换浅色或深色外观"
            @click="toggleTheme"
          >
            <svg v-if="theme === 'light'" width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
              <circle cx="12" cy="12" r="4" />
              <path d="M12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41M2 12h2M20 12h2M6.34 17.66l-1.41 1.41M19.07 4.93l-1.41 1.41" />
            </svg>
            <svg v-else width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
              <path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z" />
            </svg>
          </button>

          <button type="button" class="btn btn-primary btn-sm" @click="openCmdModal('thought')">
            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round">
              <line x1="12" y1="5" x2="12" y2="19" />
              <line x1="5" y1="12" x2="19" y2="12" />
            </svg>
            <span>速记想法</span>
          </button>
        </div>
      </header>

      <main class="workspace-main">
        <HubView
          v-if="activeView === 'hub'"
          :goal="goal"
          :summary="summary"
          :tasks="tasks"
          :thoughts="thoughts"
          :habit-matrix="habitMatrix"
          :today-review="todayReview"
          :timer="timer"
          :loading="loading"
          @navigate="switchView"
          @open-goal-modal="openGoalModal"
          @create-task="handleCreateTask"
          @toggle-task="handleToggleTask"
          @delete-task="handleDeleteTask"
          @focus-task="handleFocusTask"
          @toggle-timer="handleToggleTimer"
          @reset-timer="handleResetTimer"
          @create-thought="handleCreateThought"
          @promote-thought="handlePromoteThought"
          @convert-thought-note="handleConvertThoughtToNote"
          @update-thought-status="handleUpdateThoughtStatus"
          @toggle-habit="handleToggleHabit"
          @quick-energy="handleQuickEnergy"
        />

        <WorkView
          v-else-if="activeView === 'work'"
          :goal="goal"
          :milestones="milestones"
          @open-goal-modal="openGoalModal"
          @add-step="handleAddStep"
          @toggle-step="handleToggleStep"
          @push-step-today="handlePushStepToday"
        />

        <MindView
          v-else-if="activeView === 'mind'"
          :thoughts="thoughts"
          :notes="notes"
          @create-thought="handleCreateThought"
          @promote-thought="handlePromoteThought"
          @convert-thought-note="handleConvertThoughtToNote"
          @update-thought-status="handleUpdateThoughtStatus"
          @delete-thought="handleDeleteThought"
          @create-note="handleCreateNote"
          @update-note="handleUpdateNote"
          @delete-note="handleDeleteNote"
        />

        <PipelineView
          v-else-if="activeView === 'pipeline'"
          :jobs="jobs"
          @create-job="handleCreateJob"
          @update-job="handleUpdateJob"
          @update-job-stage="handleUpdateJobStage"
          @push-job-today="handlePushJobToday"
          @delete-job="handleDeleteJob"
        />

        <LifeView
          v-else-if="activeView === 'life'"
          :habit-matrix="habitMatrix"
          @create-habit="handleCreateHabit"
          @toggle-habit="handleToggleHabit"
          @delete-habit="handleDeleteHabit"
        />

        <ReviewView
          v-else-if="activeView === 'review'"
          :today-review="todayReview"
          :recent-reviews="recentReviews"
          :trend-points="trendPoints"
          :today-tasks="tasks"
          @save-review="handleSaveReview"
        />
      </main>
    </div>

    <!-- 全局快速捕获 / 跳转弹窗 (⌘K) -->
    <dialog ref="cmdDialogRef" class="aos-modal" closedby="any" aria-labelledby="cmd-dialog-title">
      <div class="modal-body">
        <div class="modal-head">
          <h1 id="cmd-dialog-title" class="modal-title">快速捕获与跳转</h1>
          <button type="button" class="btn btn-ghost btn-sm" @click="cmdDialogRef?.close()">Esc</button>
        </div>

        <div class="seg-bar" style="margin-bottom: 16px">
          <button type="button" class="seg-item" :class="{ active: cmdTab === 'thought' }" @click="cmdTab = 'thought'">
            停放想法
          </button>
          <button type="button" class="seg-item" :class="{ active: cmdTab === 'task' }" @click="cmdTab = 'task'">
            新建主线任务
          </button>
          <button type="button" class="seg-item" :class="{ active: cmdTab === 'nav' }" @click="cmdTab = 'nav'">
            跳转模块
          </button>
        </div>

        <div v-if="cmdTab === 'thought'" style="display: flex; flex-direction: column; gap: 12px">
          <textarea
            v-model="cmdThoughtText"
            rows="3"
            class="field field-filled"
            placeholder="脑中突然冒出的想法、待办或情绪，先停放进停车场..."
            maxlength="1000"
          ></textarea>
          <div class="flex-between">
            <div class="flex-row" style="gap: 6px">
              <button
                v-for="c in [
                  { v: 'IDEA', l: '想法' },
                  { v: 'WORK', l: '工作' },
                  { v: 'LIFE', l: '生活' },
                  { v: 'MOOD', l: '情绪' },
                ]"
                :key="c.v"
                type="button"
                class="chip"
                :class="{ active: cmdThoughtCat === c.v }"
                @click="cmdThoughtCat = c.v"
              >
                {{ c.l }}
              </button>
            </div>
            <button type="button" class="btn btn-primary" :disabled="!cmdThoughtText.trim()" @click="submitCmdThought">
              存入停车场
            </button>
          </div>
        </div>

        <div v-else-if="cmdTab === 'task'" style="display: flex; flex-direction: column; gap: 12px">
          <input
            v-model="cmdTaskTitle"
            type="text"
            class="field field-filled"
            placeholder="输入今天能落地的最小主线行动..."
            maxlength="200"
          />
          <input
            v-model="cmdTaskNote"
            type="text"
            class="field field-filled"
            placeholder="完成标准（可选，例如：只改完 1 个核心项目）"
            maxlength="500"
          />
          <div class="modal-actions" style="margin-top: 4px">
            <button type="button" class="btn btn-primary" :disabled="!cmdTaskTitle.trim()" @click="submitCmdTask">
              加入今日聚焦
            </button>
          </div>
        </div>

        <div v-else class="grid-2" style="gap: 10px">
          <button
            v-for="item in [
              { k: 'hub', t: '今日中枢', d: '主线聚焦与停车场' },
              { k: 'work', t: '主线拆解', d: '阶段里程碑与边界' },
              { k: 'mind', t: '想法与知识', d: '分流整理与卡片库' },
              { k: 'pipeline', t: '求职投递看板', d: '漏斗追踪与面试复盘' },
              { k: 'life', t: '生活节律', d: '7 天基础习惯矩阵' },
              { k: 'review', t: '每日复盘', d: '14 天精力与推进趋势' },
            ]"
            :key="item.k"
            type="button"
            class="panel-soft"
            style="padding: 12px; text-align: left"
            @click="jumpFromCmd(item.k)"
          >
            <div style="font-weight: 500; font-size: 13.5px">{{ item.t }}</div>
            <div class="muted" style="font-size: 12px">{{ item.d }}</div>
          </button>
        </div>
      </div>
    </dialog>

    <!-- 调整核心主线弹窗 -->
    <dialog ref="goalDialogRef" class="aos-modal" closedby="any" aria-labelledby="goal-dialog-title">
      <form class="modal-body" @submit.prevent="saveGoal">
        <div class="modal-head">
          <h1 id="goal-dialog-title" class="modal-title">调整当前阶段唯一主线</h1>
          <button type="button" class="btn btn-ghost btn-sm" aria-label="关闭" @click="goalDialogRef?.close()">
            ✕
          </button>
        </div>

        <div style="margin-bottom: 14px">
          <label for="goal-title-input" class="field-label">核心主线目标</label>
          <input
            id="goal-title-input"
            v-model="goalForm.title"
            type="text"
            required
            maxlength="120"
            class="field"
            placeholder="例如：拿下下一份 Java 后端核心开发 Offer"
          />
        </div>

        <div style="margin-bottom: 14px">
          <label for="goal-desc-input" class="field-label">边界守则（这段时间刻意“不做”的事）</label>
          <textarea
            id="goal-desc-input"
            v-model="goalForm.description"
            rows="3"
            maxlength="500"
            class="field"
            placeholder="例如：未来 3 周冻结副业与新语言焦虑，专注推进简历与面试。"
          ></textarea>
        </div>

        <div class="grid-2">
          <div>
            <label for="goal-start-input" class="field-label">开始日期</label>
            <input id="goal-start-input" v-model="goalForm.startDate" type="date" class="field" />
          </div>
          <div>
            <label for="goal-target-input" class="field-label">阶段检查点</label>
            <input id="goal-target-input" v-model="goalForm.targetDate" type="date" class="field" />
          </div>
        </div>

        <div class="modal-actions">
          <button type="button" class="btn btn-default" @click="goalDialogRef?.close()">取消</button>
          <button id="save-goal-btn" type="submit" class="btn btn-primary">保存主线</button>
        </div>
      </form>
    </dialog>

    <!-- Toast 轻提示 -->
    <div v-if="toast.show" class="aos-toast" :class="{ 'is-error': toast.isError }" role="status" aria-live="polite">
      {{ toast.message }}
    </div>
  </div>
</template>
