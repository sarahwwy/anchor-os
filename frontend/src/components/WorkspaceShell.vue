<script setup>
import { computed, h, onBeforeUnmount, onMounted, nextTick, reactive, ref } from 'vue'
import {
  NBadge,
  NButton,
  NDrawer,
  NDrawerContent,
  NInput,
  NLayout,
  NLayoutContent,
  NLayoutHeader,
  NLayoutSider,
  NMenu,
  NModal,
  NTabPane,
  NTab,
  NTabs,
  NTag,
  useMessage,
} from 'naive-ui'
import { api } from '../api/client'
import GlobalSearchPanel from './GlobalSearchPanel.vue'
import CalendarView from './CalendarView.vue'
import ButlerHomeView from './ButlerHomeView.vue'
import HubView from './HubView.vue'
import WorkView from './WorkView.vue'
import HealthView from './HealthView.vue'
import FinanceView from './FinanceView.vue'
import LifeView from './LifeView.vue'
import ReviewView from './ReviewView.vue'
import ReminderDrawer from './ReminderDrawer.vue'
import NotificationSettingsModal from './NotificationSettingsModal.vue'
import ButlerChatDrawer from './ButlerChatDrawer.vue'

const props = defineProps({
  theme: { type: String, required: true },
  accent: { type: String, required: true },
})

const emit = defineEmits(['toggle-theme', 'set-accent'])

const message = useMessage()

// ==================== Shell & Responsive State ====================
const activeView = ref('hub')
const workInitialTab = ref('milestones')
const hubTab = ref('butler')
// 全局搜索跳转：各视图的目标标签页（先清空再赋值，保证重复跳转同一标签也能触发 watch）
const viewTabs = ref({ health: '', finance: '', life: '', review: '' })
const sidebarCollapsed = ref(false)
const mobileNavOpen = ref(false)
const showReminderDrawer = ref(false)
const showNotifyModal = ref(false)
const showButlerChat = ref(false)
const reminderDrawerRef = ref(null)
const isMobile = ref(false)
const loading = ref(true)
const contentRef = ref(null)

// ==================== Domain Data ====================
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
const learningTopics = ref([])
const jobs = ref([])
const healthProfile = ref({
  bloodType: '',
  heightCm: null,
  weightKg: null,
  allergies: '',
  chronicConditions: '',
  regularMedications: '',
  emergencyContact: '',
})
const medicalCases = ref([])
const medicalRecords = ref([])
const medications = ref([])
const workouts = ref([])
const habitMatrix = ref({ dates: [], habits: [] })
const mediaItems = ref([])
const travelTrips = ref([])
const assetSnapshots = ref([])
const subscriptions = ref([])
const personalDocuments = ref([])
const importantPeople = ref([])
const todayReview = ref(null)
const recentReviews = ref([])
const trendPoints = ref([])
const lifeAlmanac = ref(null)
const reminders = ref([])
const personalReminders = ref([])
const butlerBriefing = ref(null)
const butlerPatrolling = ref(false)

const reminderBadgeCount = computed(() => {
  const pendingPersonal = personalReminders.value.filter((r) => r.status !== 'DONE').length
  let pendingDoses = 0
  for (const m of medications.value) {
    if (!m.active) continue
    const slots = m.slots || ['全天']
    const taken = m.todayTakenSlots || []
    pendingDoses += slots.filter((s) => !taken.includes(s)).length
  }
  return pendingPersonal + pendingDoses
})

// ==================== Pomodoro Timer ====================
const timer = reactive({
  taskId: null,
  total: 25 * 60,
  left: 25 * 60,
  running: false,
})
let timerHandle = null

// ==================== Modals ====================
const showCmdModal = ref(false)
const cmdTab = ref('thought')
const cmdThoughtText = ref('')
const cmdThoughtCat = ref('IDEA')
const cmdTaskTitle = ref('')
const cmdTaskNote = ref('')

const showGoalModal = ref(false)
const goalForm = ref({ title: '', description: '', startDate: '', targetDate: '' })

const viewTitles = {
  hub: '今日中枢',
  work: '思维与工作',
  health: '健康与运动',
  finance: '财务与理财',
  life: '生活与热爱',
  review: '复盘与年鉴',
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

const latestRunwayLabel = computed(() => {
  if (!assetSnapshots.value.length) return '盘点'
  const last = assetSnapshots.value[assetSnapshots.value.length - 1]
  const net = (last.cashAmount || 0) + (last.investmentAmount || 0) - (last.debtAmount || 0)
  if (!last.monthlyExpense) return `${Math.round(net / 10000)}w`
  return `${(Math.max(0, net) / last.monthlyExpense).toFixed(0)}月`
})

// SVG icon helper for NMenu
function makeIcon(paths) {
  return () =>
    h(
      'svg',
      {
        width: 16,
        height: 16,
        viewBox: '0 0 24 24',
        fill: 'none',
        stroke: 'currentColor',
        'stroke-width': 1.9,
        'stroke-linecap': 'round',
        'stroke-linejoin': 'round',
      },
      paths.map(([tag, attrs]) => h(tag, attrs))
    )
}

function makeMenuLabel(text, badgeText, isAmber = false) {
  return () =>
    h('div', { class: 'nmenu-label-row' }, [
      h('span', { class: 'nmenu-label-text' }, text),
      badgeText !== undefined
        ? h(
            'span',
            { class: isAmber ? 'nav-badge-amber tnum' : 'nav-badge tnum' },
            String(badgeText)
          )
        : null,
    ])
}

const menuOptions = computed(() => [
  {
    key: 'hub',
    label: makeMenuLabel('今日中枢', `${summary.value.todayDoneTasks}/${summary.value.todayTotalTasks}`),
    icon: makeIcon([
      ['rect', { x: 3, y: 3, width: 7, height: 8, rx: 1.5 }],
      ['rect', { x: 14, y: 3, width: 7, height: 5, rx: 1.5 }],
      ['rect', { x: 14, y: 12, width: 7, height: 9, rx: 1.5 }],
      ['rect', { x: 3, y: 15, width: 7, height: 6, rx: 1.5 }],
    ]),
  },
  {
    type: 'group',
    key: 'grp-core',
    label: '全维度生命域',
    children: [
      {
        key: 'work',
        label: makeMenuLabel('思维与工作', `${summary.value.milestonePercent}%`),
        icon: makeIcon([
          ['circle', { cx: 12, cy: 12, r: 9 }],
          ['circle', { cx: 12, cy: 12, r: 4 }],
          ['line', { x1: 12, y1: 3, x2: 12, y2: 5.5 }],
        ]),
      },
      {
        key: 'health',
        label: makeMenuLabel('健康与运动', `${medicalRecords.value.length + workouts.value.length}`),
        icon: makeIcon([
          ['path', { d: 'M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z' }],
        ]),
      },
      {
        key: 'finance',
        label: makeMenuLabel('财务与理财', latestRunwayLabel.value),
        icon: makeIcon([
          ['rect', { x: 2, y: 5, width: 20, height: 14, rx: 2 }],
          ['line', { x1: 2, y1: 10, x2: 22, y2: 10 }],
        ]),
      },
      {
        key: 'life',
        label: makeMenuLabel('生活与热爱', `${summary.value.todayHabitsDone}/${summary.value.totalHabits}`),
        icon: makeIcon([
          ['path', { d: 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z' }],
          ['path', { d: 'M12 7v5l3 2' }],
        ]),
      },
      {
        key: 'review',
        label: makeMenuLabel('复盘与年鉴', '14天'),
        icon: makeIcon([
          ['path', { d: 'M3 3v18h18' }],
          ['path', { d: 'm7 15 4-4 4 3 5-6' }],
        ]),
      },
    ],
  },
])

function switchView(view) {
  if (view === 'reminders') {
    showReminderDrawer.value = true
    return
  }
  if (view === 'pipeline') {
    workInitialTab.value = 'pipeline'
    activeView.value = 'work'
  } else if (view === 'mind') {
    workInitialTab.value = 'mind'
    activeView.value = 'work'
  } else {
    if (view === 'work') {
      workInitialTab.value = 'milestones'
    }
    activeView.value = view
  }
  mobileNavOpen.value = false
  contentRef.value?.scrollTo({ top: 0 })
}

function openReminderDrawer(openCreateModal = false) {
  showReminderDrawer.value = true
  if (openCreateModal) {
    setTimeout(() => reminderDrawerRef.value?.openCreate(), 60)
  }
}

function handleToggleTheme() {
  emit('toggle-theme')
  message.info(props.theme === 'dark' ? '已切换至极简白浅色模式' : '已切换至深色模式')
}

function handleSetAccent(next) {
  emit('set-accent', next)
  message.info(next === 'warm' ? '已切换至暖煦橙主色' : '已切换至清朗蓝主色')
}

// ==================== Data Fetching ====================
async function refreshSummary() {
  const [s, r, b] = await Promise.all([api.getSummary(), api.getReminders(), api.getButlerBriefing()])
  summary.value = s
  reminders.value = r
  butlerBriefing.value = b
}

async function refreshAlmanac(year) {
  try {
    lifeAlmanac.value = await api.getLifeAlmanac(year)
  } catch {}
}

async function handleButlerPatrol() {
  butlerPatrolling.value = true
  try {
    await api.runButlerPatrol()
    butlerBriefing.value = await api.getButlerBriefing()
    message.success('管家已完成跨领域巡检')
  } catch (err) {
    message.error(err.message)
  } finally {
    butlerPatrolling.value = false
  }
}

async function handleDismissButlerAlert(id) {
  try {
    await api.dismissButlerAlert(id)
    butlerBriefing.value = await api.getButlerBriefing()
  } catch (err) {
    message.error(err.message)
  }
}

async function handleOpenEveningDraft(callback) {
  try {
    const draft = await api.getEveningDraft()
    callback?.(draft)
  } catch (err) {
    message.error(err.message)
    callback?.(null)
  }
}

async function loadAll() {
  loading.value = true
  try {
    const [
      summaryData,
      reminderData,
      personalRemData,
      briefingData,
      goalData,
      taskData,
      milestoneData,
      thoughtData,
      noteData,
      learningData,
      jobData,
      healthProfileData,
      caseData,
      medicalData,
      medData,
      workoutData,
      habitData,
      mediaData,
      tripData,
      snapshotData,
      subData,
      docData,
      peopleData,
      todayRevData,
      recentRevData,
      trendData,
      almanacData,
    ] = await Promise.all([
      api.getSummary(),
      api.getReminders(),
      api.listPersonalReminders(),
      api.getButlerBriefing(),
      api.getMainlineGoal(),
      api.listFocusTasks(),
      api.listMilestones(),
      api.listThoughts(),
      api.listNotes(),
      api.listLearningTopics(),
      api.listJobs(),
      api.getHealthProfile(),
      api.listMedicalCases(),
      api.listMedicalRecords(),
      api.listMedications(),
      api.listWorkouts(),
      api.getHabitMatrix(7),
      api.listMediaItems(),
      api.listTravelTrips(),
      api.listAssetSnapshots(),
      api.listSubscriptions(),
      api.listPersonalDocuments(),
      api.listImportantPeople(),
      api.getReviewByDate(),
      api.listReviews(),
      api.getReviewTrend(14),
      api.getLifeAlmanac(),
    ])

    summary.value = summaryData
    reminders.value = reminderData
    personalReminders.value = personalRemData
    butlerBriefing.value = briefingData
    goal.value = goalData
    tasks.value = taskData
    milestones.value = milestoneData
    thoughts.value = thoughtData
    notes.value = noteData
    learningTopics.value = learningData
    jobs.value = jobData
    healthProfile.value = healthProfileData
    medicalCases.value = caseData
    medicalRecords.value = medicalData
    medications.value = medData
    workouts.value = workoutData
    habitMatrix.value = habitData
    mediaItems.value = mediaData
    travelTrips.value = tripData
    assetSnapshots.value = snapshotData
    subscriptions.value = subData
    personalDocuments.value = docData
    importantPeople.value = peopleData
    todayReview.value = todayRevData
    recentReviews.value = recentRevData
    trendPoints.value = trendData
    lifeAlmanac.value = almanacData

    if (!timer.taskId && tasks.value.length > 0) {
      const firstTodo = tasks.value.find((t) => t.status === 'TODO')
      timer.taskId = firstTodo ? firstTodo.id : tasks.value[0].id
    }
  } catch (err) {
    message.error(err.message || '连接后端服务失败，请确认 Spring Boot 已启动')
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
      message.success('完成 1 个专注周期，起身活动 5 分钟吧')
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
  showGoalModal.value = true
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
    showGoalModal.value = false
    await refreshSummary()
    message.success('主线目标已更新')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleCreateTask(payload) {
  try {
    await api.createFocusTask(payload)
    tasks.value = await api.listFocusTasks()
    await refreshSummary()
    message.success('已加入今日聚焦')
  } catch (err) {
    message.error(err.message)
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
    message.error(err.message)
  }
}

async function handleDeleteTask(id) {
  try {
    await api.deleteFocusTask(id)
    tasks.value = await api.listFocusTasks()
    await refreshSummary()
    message.success('已移除任务')
  } catch (err) {
    message.error(err.message)
  }
}

// ==================== Milestones Handlers ====================
async function handleAddStep({ milestoneId, text }) {
  try {
    await api.addMilestoneStep(milestoneId, text)
    milestones.value = await api.listMilestones()
    await refreshSummary()
    message.success('已追加拆解步骤')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleToggleStep(stepId) {
  try {
    await api.toggleMilestoneStep(stepId)
    milestones.value = await api.listMilestones()
    await refreshSummary()
  } catch (err) {
    message.error(err.message)
  }
}

async function handlePushStepToday(stepId) {
  try {
    await api.pushMilestoneStepToToday(stepId)
    tasks.value = await api.listFocusTasks()
    await refreshSummary()
    message.success('已推入今日聚焦任务')
  } catch (err) {
    message.error(err.message)
  }
}

// ==================== Mind Handlers ====================
async function handleCreateThought(payload) {
  try {
    await api.createThought(payload)
    thoughts.value = await api.listThoughts()
    await refreshSummary()
    message.success('已存入想法停车场')
  } catch (err) {
    message.error(err.message)
  }
}

async function handlePromoteThought(id) {
  try {
    await api.promoteThought(id)
    const [thData, taskData] = await Promise.all([api.listThoughts(), api.listFocusTasks()])
    thoughts.value = thData
    tasks.value = taskData
    await refreshSummary()
    message.success('已转为今日聚焦任务')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleConvertThoughtToNote(id) {
  try {
    await api.convertThoughtToNote(id)
    const [thData, noteData] = await Promise.all([api.listThoughts(), api.listNotes()])
    thoughts.value = thData
    notes.value = noteData
    await refreshSummary()
    message.success('已沉淀为知识卡片')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleUpdateThoughtStatus({ id, status }) {
  try {
    await api.updateThoughtStatus(id, status)
    thoughts.value = await api.listThoughts()
    await refreshSummary()
    message.info(status === 'DROPPED' ? '已放下该条想法' : '已更新想法状态')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleDeleteThought(id) {
  try {
    await api.deleteThought(id)
    thoughts.value = await api.listThoughts()
    await refreshSummary()
    message.success('已删除')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleCreateNote(payload) {
  try {
    await api.createNote(payload)
    notes.value = await api.listNotes()
    await refreshSummary()
    message.success('知识卡片已创建')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleUpdateNote({ id, ...payload }) {
  try {
    await api.updateNote(id, payload)
    notes.value = await api.listNotes()
    message.success('知识卡片已保存')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleDeleteNote(id) {
  try {
    await api.deleteNote(id)
    notes.value = await api.listNotes()
    await refreshSummary()
    message.success('已删除知识卡片')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleEvaluateThought({ id, ...payload }) {
  try {
    await api.evaluateThought(id, payload)
    thoughts.value = await api.listThoughts()
    await refreshSummary()
    message.success('想法评估与孵化卡已保存')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleIncubateMilestone(id) {
  try {
    await api.incubateThoughtToMilestone(id)
    const [thData, msData] = await Promise.all([api.listThoughts(), api.listMilestones()])
    thoughts.value = thData
    milestones.value = msData
    await refreshSummary()
    message.success('已立项为阶段里程碑，可在「主线拆解」查看')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleCreateLearning(payload) {
  try {
    await api.createLearningTopic(payload)
    learningTopics.value = await api.listLearningTopics()
    message.success('学习主题已创建')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleUpdateLearning({ id, ...payload }) {
  try {
    await api.updateLearningTopic(id, payload)
    learningTopics.value = await api.listLearningTopics()
    message.success('学习主题已更新')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleDeleteLearning(id) {
  try {
    await api.deleteLearningTopic(id)
    learningTopics.value = await api.listLearningTopics()
    message.success('已删除学习主题')
  } catch (err) {
    message.error(err.message)
  }
}

// ==================== Pipeline Handlers ====================
async function handleCreateJob(payload) {
  try {
    await api.createJob(payload)
    jobs.value = await api.listJobs()
    await refreshSummary()
    message.success('已记录新投递岗位')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleUpdateJob({ id, ...payload }) {
  try {
    await api.updateJob(id, payload)
    jobs.value = await api.listJobs()
    await refreshSummary()
    message.success('岗位信息已保存')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleUpdateJobStage({ id, stage }) {
  try {
    await api.updateJobStage(id, stage)
    jobs.value = await api.listJobs()
    await refreshSummary()
    message.success('岗位阶段已更新')
  } catch (err) {
    message.error(err.message)
  }
}

async function handlePushJobToday(id) {
  try {
    await api.pushJobNextStepToToday(id)
    tasks.value = await api.listFocusTasks()
    await refreshSummary()
    message.success('已推送下一步至今日聚焦')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleDeleteJob(id) {
  try {
    await api.deleteJob(id)
    jobs.value = await api.listJobs()
    await refreshSummary()
    message.success('已删除岗位记录')
  } catch (err) {
    message.error(err.message)
  }
}

// ==================== Health Handlers ====================
async function handleUpdateHealthProfile(payload) {
  try {
    healthProfile.value = await api.updateHealthProfile(payload)
    message.success('个人基础健康卡已保存')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleCreateCase(payload) {
  try {
    await api.createMedicalCase(payload)
    medicalCases.value = await api.listMedicalCases()
    message.success('已新建长期病程流水线')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleUpdateCase({ id, ...payload }) {
  try {
    await api.updateMedicalCase(id, payload)
    medicalCases.value = await api.listMedicalCases()
    message.success('病程信息已更新')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleUpdateCaseStage({ id, stage }) {
  try {
    await api.updateMedicalCaseStage(id, stage)
    medicalCases.value = await api.listMedicalCases()
    message.success('病程阶段已更新')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleDeleteCase(id) {
  try {
    await api.deleteMedicalCase(id)
    const [cases, recs] = await Promise.all([api.listMedicalCases(), api.listMedicalRecords()])
    medicalCases.value = cases
    medicalRecords.value = recs
    message.success('已删除病程（历史就诊记录已保留）')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleCreateMedical({ inlineDrugs = [], createFollowUpReminder = false, ...payload }) {
  try {
    const created = await api.createMedicalRecord(payload)
    for (const drug of inlineDrugs) {
      await api.createMedication({ ...drug, medicalRecordId: created.id })
    }
    if (createFollowUpReminder && payload.followUpDate) {
      await api.createPersonalReminder({
        title: `复查提醒：${payload.diseaseName || payload.diagnosis || payload.hospital}`,
        content: [
          `医院：${payload.hospital}${payload.department ? ' · ' + payload.department : ''}`,
          payload.doctorName ? `医生：${payload.doctorName}` : '',
          payload.notes ? `备注：${payload.notes}` : '',
          '备忘：携带医保卡与上次化验单/处方。',
        ]
          .filter(Boolean)
          .join('\n'),
        category: 'MEDICAL',
        remindDate: payload.followUpDate,
        remindTime: '09:00',
        repeatRule: 'NONE',
        priority: 'HIGH',
        pinned: true,
        attachmentUrls: payload.attachmentUrls || '',
      })
    }
    const [mCases, mRecs, meds, pRems] = await Promise.all([
      api.listMedicalCases(),
      api.listMedicalRecords(),
      api.listMedications(),
      api.listPersonalReminders(),
    ])
    medicalCases.value = mCases
    medicalRecords.value = mRecs
    medications.value = meds
    personalReminders.value = pRems
    await refreshSummary()
    await refreshAlmanac()
    message.success(
      inlineDrugs.length > 0
        ? `就医档案已保存，并生成 ${inlineDrugs.length} 条每日用药提醒`
        : '已新增看病/复诊记录'
    )
  } catch (err) {
    message.error(err.message)
  }
}

async function handleUpdateMedical({ id, inlineDrugs = [], ...payload }) {
  try {
    await api.updateMedicalRecord(id, payload)
    for (const drug of inlineDrugs) {
      await api.createMedication({ ...drug, medicalRecordId: id })
    }
    const [mCases, mRecs, meds] = await Promise.all([
      api.listMedicalCases(),
      api.listMedicalRecords(),
      api.listMedications(),
    ])
    medicalCases.value = mCases
    medicalRecords.value = mRecs
    medications.value = meds
    await refreshSummary()
    message.success('就医记录已更新')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleDeleteMedical(id) {
  try {
    await api.deleteMedicalRecord(id)
    const [mCases, mRecs, meds] = await Promise.all([
      api.listMedicalCases(),
      api.listMedicalRecords(),
      api.listMedications(),
    ])
    medicalCases.value = mCases
    medicalRecords.value = mRecs
    medications.value = meds
    await refreshSummary()
    message.success('已删除就医记录')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleCreateMedication(payload) {
  try {
    await api.createMedication(payload)
    medications.value = await api.listMedications()
    message.success('已添加用药与吃法提醒')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleUpdateMedication({ id, ...payload }) {
  try {
    await api.updateMedication(id, payload)
    medications.value = await api.listMedications()
    message.success('用药方案已更新')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleDeleteMedication(id) {
  try {
    await api.deleteMedication(id)
    medications.value = await api.listMedications()
    message.success('已删除用药方案')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleToggleDose({ planId, slot }) {
  try {
    const res = await api.toggleMedicationDose(planId, slot)
    medications.value = await api.listMedications()
    message.success(res.taken ? `已记录 ${slot} 服药完成` : `已取消 ${slot} 服药打卡`)
  } catch (err) {
    message.error(err.message)
  }
}

async function handleCreateWorkout(payload) {
  try {
    await api.createWorkout(payload)
    const [wData, pData] = await Promise.all([api.listWorkouts(), api.getHealthProfile()])
    workouts.value = wData
    healthProfile.value = pData
    await refreshAlmanac()
    message.success('运动记录已保存')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleDeleteWorkout(id) {
  try {
    await api.deleteWorkout(id)
    workouts.value = await api.listWorkouts()
    await refreshAlmanac()
    message.success('已删除运动记录')
  } catch (err) {
    message.error(err.message)
  }
}

// ==================== Personal Reminder & Memo Handlers ====================
async function handleCreateReminder(payload) {
  try {
    await api.createPersonalReminder(payload)
    personalReminders.value = await api.listPersonalReminders()
    await refreshSummary()
    message.success('已保存提醒与备忘')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleUpdateReminder({ id, ...payload }) {
  try {
    await api.updatePersonalReminder(id, payload)
    personalReminders.value = await api.listPersonalReminders()
    await refreshSummary()
    message.success('提醒与备忘已更新')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleCompleteReminder(id) {
  try {
    const res = await api.completePersonalReminder(id)
    personalReminders.value = await api.listPersonalReminders()
    await refreshSummary()
    message.success(res.hint || '已更新提醒状态')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleSnoozeReminder({ id, days = 1 }) {
  try {
    await api.snoozePersonalReminder(id, days)
    personalReminders.value = await api.listPersonalReminders()
    await refreshSummary()
    message.info(`已顺延 ${days} 天后再提醒`)
  } catch (err) {
    message.error(err.message)
  }
}

async function handleTogglePinReminder(id) {
  try {
    await api.togglePinReminder(id)
    personalReminders.value = await api.listPersonalReminders()
  } catch (err) {
    message.error(err.message)
  }
}

async function handleDeleteReminder(id) {
  try {
    await api.deletePersonalReminder(id)
    personalReminders.value = await api.listPersonalReminders()
    await refreshSummary()
    message.success('已删除提醒备忘')
  } catch (err) {
    message.error(err.message)
  }
}

// ==================== Life Handlers ====================
async function handleCreateHabit(payload) {
  try {
    await api.createHabit(payload)
    habitMatrix.value = await api.getHabitMatrix(7)
    await refreshSummary()
    message.success('已新增生活习惯')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleToggleHabit({ habitId, date }) {
  try {
    await api.toggleHabitCheckin(habitId, date)
    habitMatrix.value = await api.getHabitMatrix(7)
    await refreshSummary()
  } catch (err) {
    message.error(err.message)
  }
}

async function handleDeleteHabit(habitId) {
  try {
    await api.deleteHabit(habitId)
    habitMatrix.value = await api.getHabitMatrix(7)
    await refreshSummary()
    message.success('已删除习惯项')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleCreateMedia(payload) {
  try {
    await api.createMediaItem(payload)
    mediaItems.value = await api.listMediaItems()
    message.success('已添加到书影音馆')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleUpdateMedia({ id, ...payload }) {
  try {
    await api.updateMediaItem(id, payload)
    mediaItems.value = await api.listMediaItems()
    message.success('书影音记录已保存')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleDeleteMedia(id) {
  try {
    await api.deleteMediaItem(id)
    mediaItems.value = await api.listMediaItems()
    message.success('已删除书影音记录')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleCreateTrip(payload) {
  try {
    await api.createTravelTrip(payload)
    travelTrips.value = await api.listTravelTrips()
    message.success('已新建旅行计划/足迹')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleUpdateTrip({ id, ...payload }) {
  try {
    await api.updateTravelTrip(id, payload)
    travelTrips.value = await api.listTravelTrips()
    message.success('旅行记录已保存')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleDeleteTrip(id) {
  try {
    await api.deleteTravelTrip(id)
    travelTrips.value = await api.listTravelTrips()
    await refreshSummary()
    await refreshAlmanac()
    message.success('已删除旅行记录')
  } catch (err) {
    message.error(err.message)
  }
}

// ==================== Finance Handlers ====================
async function handleSaveSnapshot(payload) {
  try {
    await api.saveAssetSnapshot(payload)
    assetSnapshots.value = await api.listAssetSnapshots()
    await refreshAlmanac()
    message.success('月度资产快照已保存')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleDeleteSnapshot(id) {
  try {
    await api.deleteAssetSnapshot(id)
    assetSnapshots.value = await api.listAssetSnapshots()
    await refreshAlmanac()
    message.success('已删除资产快照')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleCreateSubscription(payload) {
  try {
    await api.createSubscription(payload)
    subscriptions.value = await api.listSubscriptions()
    await refreshSummary()
    message.success('已新增固定订阅')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleUpdateSubscription({ id, ...payload }) {
  try {
    await api.updateSubscription(id, payload)
    subscriptions.value = await api.listSubscriptions()
    await refreshSummary()
    message.success('固定订阅已更新')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleDeleteSubscription(id) {
  try {
    await api.deleteSubscription(id)
    subscriptions.value = await api.listSubscriptions()
    await refreshSummary()
    message.success('已删除固定订阅')
  } catch (err) {
    message.error(err.message)
  }
}

// ==================== V3.2 Documents & Important People Handlers ====================
async function handleCreateDocument(payload) {
  try {
    await api.createPersonalDocument(payload)
    personalDocuments.value = await api.listPersonalDocuments()
    await refreshSummary()
    message.success('已登记证件/合同/保单档案')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleUpdateDocument({ id, ...payload }) {
  try {
    await api.updatePersonalDocument(id, payload)
    personalDocuments.value = await api.listPersonalDocuments()
    await refreshSummary()
    message.success('证件/合同档案已更新')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleDeleteDocument(id) {
  try {
    await api.deletePersonalDocument(id)
    personalDocuments.value = await api.listPersonalDocuments()
    await refreshSummary()
    message.success('已删除证件/合同档案')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleCreatePerson(payload) {
  try {
    await api.createImportantPerson(payload)
    importantPeople.value = await api.listImportantPeople()
    await refreshSummary()
    message.success('已添加重要人脉备忘')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleUpdatePerson({ id, ...payload }) {
  try {
    await api.updateImportantPerson(id, payload)
    importantPeople.value = await api.listImportantPeople()
    await refreshSummary()
    message.success('人脉档案已更新')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleMarkContacted(id) {
  try {
    await api.markPersonContacted(id)
    importantPeople.value = await api.listImportantPeople()
    await refreshSummary()
    message.success('已记录今日问候 ✓')
  } catch (err) {
    message.error(err.message)
  }
}

async function handleDeletePerson(id) {
  try {
    await api.deleteImportantPerson(id)
    importantPeople.value = await api.listImportantPeople()
    await refreshSummary()
    message.success('已删除人脉备忘')
  } catch (err) {
    message.error(err.message)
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
    message.success(`今日精力已记录为 ${level} / 5`)
  } catch (err) {
    message.error(err.message)
  }
}

async function handleSaveReview(payload) {
  try {
    todayReview.value = await api.saveReview(payload)
    const [revData, trendData] = await Promise.all([api.listReviews(), api.getReviewTrend(14)])
    recentReviews.value = revData
    trendPoints.value = trendData
    await refreshSummary()
    message.success('今日复盘已保存')
  } catch (err) {
    message.error(err.message)
  }
}

// ==================== Global Command Modal (⌘K) ====================
function openCmdModal(tab = 'thought') {
  cmdTab.value = tab
  showCmdModal.value = true
}

async function submitCmdThought() {
  const content = cmdThoughtText.value.trim()
  if (!content) return
  await handleCreateThought({ content, category: cmdThoughtCat.value })
  cmdThoughtText.value = ''
  showCmdModal.value = false
}

async function submitCmdTask() {
  const title = cmdTaskTitle.value.trim()
  if (!title) return
  await handleCreateTask({ title, notes: cmdTaskNote.value.trim(), originLabel: '快捷新建' })
  cmdTaskTitle.value = ''
  cmdTaskNote.value = ''
  showCmdModal.value = false
}

function navigateFromSearch(link) {
  const [view, tab] = String(link || '').split('/')
  showCmdModal.value = false
  if (view === 'reminders') {
    showReminderDrawer.value = true
    return
  }
  if (view === 'work') {
    switchView(tab === 'pipeline' ? 'pipeline' : tab === 'mind' ? 'mind' : 'work')
    return
  }
  if (view in viewTabs.value) {
    viewTabs.value[view] = ''
    switchView(view)
    nextTick(() => {
      viewTabs.value[view] = tab || ''
    })
  }
}

function jumpFromCmd(view) {
  showCmdModal.value = false
  switchView(view)
}

function updateViewport() {
  isMobile.value = window.innerWidth <= 960
}

function onGlobalKeydown(e) {
  if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'k') {
    e.preventDefault()
    showCmdModal.value = !showCmdModal.value
  }
}

onMounted(() => {
  updateViewport()
  window.addEventListener('resize', updateViewport)
  window.addEventListener('keydown', onGlobalKeydown)
  loadAll()
})

onBeforeUnmount(() => {
  stopTimerInterval()
  window.removeEventListener('resize', updateViewport)
  window.removeEventListener('keydown', onGlobalKeydown)
})
</script>

<template>
  <div class="aos-app" :data-theme="theme" :data-accent="accent">
    <NLayout position="absolute" has-sider>
      <!-- 桌面端左侧 Naive UI 折叠导航栏 -->
      <NLayoutSider
        v-if="!isMobile"
        bordered
        collapse-mode="width"
        :collapsed-width="68"
        :width="240"
        :collapsed="sidebarCollapsed"
        class="aos-n-sider"
        content-style="display: flex; flex-direction: column; height: 100%; overflow: hidden;"
      >
        <div class="sidebar-brand">
          <div class="brand-left">
            <div class="brand-logo" aria-hidden="true">
              <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.3" stroke-linecap="round" stroke-linejoin="round">
                <circle cx="12" cy="5" r="2.4" />
                <line x1="12" y1="7.4" x2="12" y2="21" />
                <path d="M5 13H2a10 10 0 0 0 20 0h-3" />
              </svg>
            </div>
            <div v-if="!sidebarCollapsed" class="brand-title">
              <span>AnchorOS</span>
              <span class="brand-pill">锚点</span>
            </div>
          </div>

          <NButton
            v-if="!sidebarCollapsed"
            quaternary
            size="small"
            circle
            title="收起侧栏"
            aria-label="收起侧栏"
            @click="sidebarCollapsed = true"
          >
            <template #icon>
              <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <rect x="3" y="3" width="18" height="18" rx="2" />
                <line x1="9" y1="3" x2="9" y2="21" />
              </svg>
            </template>
          </NButton>
        </div>

        <div v-if="sidebarCollapsed" style="padding: 8px 0 0; display: flex; justify-content: center">
          <NButton quaternary size="small" circle title="展开侧栏" aria-label="展开侧栏" @click="sidebarCollapsed = false">
            <template #icon>
              <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <rect x="3" y="3" width="18" height="18" rx="2" />
                <line x1="9" y1="3" x2="9" y2="21" />
              </svg>
            </template>
          </NButton>
        </div>

        <div style="flex: 1; overflow-y: auto; padding: 6px 0">
          <NMenu
            :value="activeView"
            :collapsed="sidebarCollapsed"
            :collapsed-width="68"
            :collapsed-icon-size="18"
            :indent="16"
            :options="menuOptions"
            @update:value="switchView"
          />
        </div>

        <!-- 侧栏实时番茄钟停靠条 -->
        <div v-if="showSidebarTimer && !sidebarCollapsed" class="sidebar-timer">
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
            <NButton type="primary" size="tiny" style="flex: 1" @click="handleToggleTimer()">
              {{ timer.running ? '暂停' : '继续' }}
            </NButton>
            <NButton size="tiny" @click="switchView('hub')">查看</NButton>
          </div>
        </div>

        <div class="sidebar-footer">
          <div class="flex-row" style="min-width: 0; padding: 0 4px">
            <div class="user-avatar">A</div>
            <div v-if="!sidebarCollapsed" style="min-width: 0">
              <div style="font-size: 12.5px; font-weight: 500">个人工作空间</div>
              <div class="muted tnum" style="font-size: 12px">主线第 {{ summary.mainlineDays }} 天</div>
            </div>
          </div>
        </div>
      </NLayoutSider>

      <!-- 移动端抽屉导航 -->
      <NDrawer v-model:show="mobileNavOpen" :width="256" placement="left">
        <NDrawerContent title="AnchorOS · 锚点" body-content-style="padding: 8px 0">
          <NMenu :value="activeView" :indent="16" :options="menuOptions" @update:value="switchView" />
        </NDrawerContent>
      </NDrawer>

      <!-- 右侧主内容区（顶部固定 + 内容区独立滚动） -->
      <NLayout
        style="height: 100%; background: var(--bg-page)"
        content-style="display: flex; flex-direction: column; height: 100%; overflow: hidden;"
      >
        <NLayoutHeader bordered class="topbar">
          <div class="topbar-left">
            <NButton
              v-if="isMobile"
              quaternary
              size="small"
              aria-label="打开菜单"
              @click="mobileNavOpen = true"
            >
              <template #icon>
                <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
                  <line x1="3" y1="6" x2="21" y2="6" />
                  <line x1="3" y1="12" x2="21" y2="12" />
                  <line x1="3" y1="18" x2="21" y2="18" />
                </svg>
              </template>
            </NButton>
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
                搜索全部内容、快速停放想法、新建任务或跳转视图...
              </span>
            </span>
            <kbd class="cmd-kbd">⌘K</kbd>
          </button>

          <div class="topbar-right">
            <!-- 清朗蓝 / 暖煦橙 双主色切换 -->
            <div class="accent-switch" role="radiogroup" aria-label="切换主题主色">
              <button
                id="accent-blue-btn"
                type="button"
                class="accent-opt"
                :class="{ active: accent === 'blue' }"
                :aria-checked="String(accent === 'blue')"
                title="清朗蓝主色"
                @click="handleSetAccent('blue')"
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
                @click="handleSetAccent('warm')"
              >
                <span class="accent-dot" style="background: #c85a19"></span>
                <span class="hide-sm">暖煦橙</span>
              </button>
            </div>

            <!-- 浅色 / 深色切换 -->
            <NButton
              id="theme-toggle-btn"
              size="small"
              secondary
              title="切换浅色 / 深色外观"
              aria-label="切换浅色或深色外观"
              @click="handleToggleTheme"
            >
              <template #icon>
                <svg v-if="theme === 'light'" width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
                  <circle cx="12" cy="12" r="4" />
                  <path d="M12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41M2 12h2M20 12h2M6.34 17.66l-1.41 1.41M19.07 4.93l-1.41 1.41" />
                </svg>
                <svg v-else width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
                  <path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z" />
                </svg>
              </template>
            </NButton>

            <!-- 全局提醒与备忘抽屉入口（带待办/待服药角标） -->
            <NBadge :value="reminderBadgeCount" :max="99" :show="reminderBadgeCount > 0">
              <NButton
                id="reminder-drawer-btn"
                size="small"
                secondary
                title="提醒与备忘中心"
                aria-label="打开提醒与备忘中心"
                @click="openReminderDrawer(false)"
              >
                <template #icon>
                  <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                    <path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9" />
                    <path d="M13.73 21a2 2 0 0 1-3.46 0" />
                  </svg>
                </template>
                <span class="hide-sm">提醒备忘</span>
              </NButton>
            </NBadge>

            <!-- AI 个人管家对话抽屉入口 (V3.3) -->
            <NButton
              id="butler-chat-btn"
              size="small"
              type="primary"
              secondary
              title="一句话问管家 / 跨库检索与草稿建单"
              aria-label="打开个人管家对话"
              @click="showButlerChat = true"
            >
              ✨ 问管家
            </NButton>

            <NButton type="primary" size="small" @click="openCmdModal('thought')">
              + 速记想法
            </NButton>
          </div>
        </NLayoutHeader>

        <NLayoutContent
          ref="contentRef"
          style="flex: 1; min-height: 0"
          content-style="background: var(--bg-page); min-height: 100%;"
        >
          <main class="workspace-main">
            <NTabs
              v-if="activeView === 'hub'"
              v-model:value="hubTab"
              type="segment"
              size="small"
              style="width: 340px; max-width: 100%; margin-bottom: 12px"
            >
              <NTab name="butler">✨ 个人管家</NTab>
              <NTab name="today">今日看板</NTab>
              <NTab name="calendar">日历</NTab>
            </NTabs>
            <ButlerHomeView
              v-if="activeView === 'hub' && hubTab === 'butler'"
              :goal="goal"
              :tasks="tasks"
              :habit-matrix="habitMatrix"
              :today-review="todayReview"
              :personal-reminders="personalReminders"
              :medications="medications"
              :butler-briefing="butlerBriefing"
              :butler-patrolling="butlerPatrolling"
              @navigate="switchView"
              @butler-patrol="handleButlerPatrol"
              @dismiss-butler-alert="handleDismissButlerAlert"
              @open-evening-draft="handleOpenEveningDraft"
              @save-evening-review="handleSaveReview"
              @open-notify-settings="showNotifyModal = true"
              @create-task="handleCreateTask"
              @toggle-task="handleToggleTask"
              @toggle-habit="handleToggleHabit"
              @toggle-dose="handleToggleDose"
              @complete-reminder="handleCompleteReminder"
              @snooze-reminder="handleSnoozeReminder"
              @quick-energy="handleQuickEnergy"
              @executed="refreshAll"
            />
            <CalendarView
              v-else-if="activeView === 'hub' && hubTab === 'calendar'"
              @navigate="navigateFromSearch"
            />
            <HubView
              v-else-if="activeView === 'hub'"
              :goal="goal"
              :summary="summary"
              :tasks="tasks"
              :thoughts="thoughts"
              :habit-matrix="habitMatrix"
              :today-review="todayReview"
              :reminders="reminders"
              :personal-reminders="personalReminders"
              :medications="medications"
              :butler-briefing="butlerBriefing"
              :butler-patrolling="butlerPatrolling"
              :timer="timer"
              :loading="loading"
              @navigate="switchView"
              @open-goal-modal="openGoalModal"
              @open-reminder-drawer="openReminderDrawer"
              @butler-patrol="handleButlerPatrol"
              @dismiss-butler-alert="handleDismissButlerAlert"
              @open-evening-draft="handleOpenEveningDraft"
              @save-evening-review="handleSaveReview"
              @open-notify-settings="showNotifyModal = true"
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
              @toggle-dose="handleToggleDose"
              @complete-reminder="handleCompleteReminder"
              @snooze-reminder="handleSnoozeReminder"
              @quick-energy="handleQuickEnergy"
            />

            <WorkView
              v-else-if="activeView === 'work'"
              :goal="goal"
              :milestones="milestones"
              :thoughts="thoughts"
              :notes="notes"
              :learning-topics="learningTopics"
              :jobs="jobs"
              :initial-tab="workInitialTab"
              @open-goal-modal="openGoalModal"
              @add-step="handleAddStep"
              @toggle-step="handleToggleStep"
              @push-step-today="handlePushStepToday"
              @create-thought="handleCreateThought"
              @evaluate-thought="handleEvaluateThought"
              @incubate-milestone="handleIncubateMilestone"
              @promote-thought="handlePromoteThought"
              @convert-thought-note="handleConvertThoughtToNote"
              @update-thought-status="handleUpdateThoughtStatus"
              @delete-thought="handleDeleteThought"
              @create-note="handleCreateNote"
              @update-note="handleUpdateNote"
              @delete-note="handleDeleteNote"
              @create-learning="handleCreateLearning"
              @update-learning="handleUpdateLearning"
              @delete-learning="handleDeleteLearning"
              @create-job="handleCreateJob"
              @update-job="handleUpdateJob"
              @update-job-stage="handleUpdateJobStage"
              @push-job-today="handlePushJobToday"
              @delete-job="handleDeleteJob"
            />

            <HealthView
              v-else-if="activeView === 'health'"
              :initial-tab="viewTabs.health"
              :profile="healthProfile"
              :medical-cases="medicalCases"
              :medical-records="medicalRecords"
              :medications="medications"
              :workouts="workouts"
              @update-profile="handleUpdateHealthProfile"
              @create-case="handleCreateCase"
              @update-case="handleUpdateCase"
              @update-case-stage="handleUpdateCaseStage"
              @delete-case="handleDeleteCase"
              @create-medical="handleCreateMedical"
              @update-medical="handleUpdateMedical"
              @delete-medical="handleDeleteMedical"
              @create-medication="handleCreateMedication"
              @update-medication="handleUpdateMedication"
              @delete-medication="handleDeleteMedication"
              @toggle-dose="handleToggleDose"
              @refresh-medications="async () => { medications = await api.listMedications() }"
              @create-reminder="handleCreateReminder"
              @create-workout="handleCreateWorkout"
              @delete-workout="handleDeleteWorkout"
            />

            <FinanceView
              v-else-if="activeView === 'finance'"
              :initial-tab="viewTabs.finance"
              :snapshots="assetSnapshots"
              :subscriptions="subscriptions"
              :documents="personalDocuments"
              @save-snapshot="handleSaveSnapshot"
              @delete-snapshot="handleDeleteSnapshot"
              @create-subscription="handleCreateSubscription"
              @update-subscription="handleUpdateSubscription"
              @delete-subscription="handleDeleteSubscription"
              @create-document="handleCreateDocument"
              @update-document="handleUpdateDocument"
              @delete-document="handleDeleteDocument"
            />

            <LifeView
              v-else-if="activeView === 'life'"
              :initial-tab="viewTabs.life"
              :habit-matrix="habitMatrix"
              :media-items="mediaItems"
              :travel-trips="travelTrips"
              :important-people="importantPeople"
              @create-habit="handleCreateHabit"
              @toggle-habit="handleToggleHabit"
              @delete-habit="handleDeleteHabit"
              @create-media="handleCreateMedia"
              @update-media="handleUpdateMedia"
              @delete-media="handleDeleteMedia"
              @create-trip="handleCreateTrip"
              @update-trip="handleUpdateTrip"
              @delete-trip="handleDeleteTrip"
              @create-person="handleCreatePerson"
              @update-person="handleUpdatePerson"
              @mark-contacted="handleMarkContacted"
              @delete-person="handleDeletePerson"
            />

            <ReviewView
              v-else-if="activeView === 'review'"
              :initial-tab="viewTabs.review"
              :today-review="todayReview"
              :recent-reviews="recentReviews"
              :trend-points="trendPoints"
              :today-tasks="tasks"
              :almanac="lifeAlmanac"
              @save-review="handleSaveReview"
              @change-almanac-year="refreshAlmanac"
            />
          </main>
        </NLayoutContent>
      </NLayout>
    </NLayout>

    <!-- 全局快速捕获 / 跳转弹窗 (Naive UI NModal) -->
    <NModal v-model:show="showCmdModal" preset="card" title="快速捕获与跳转" style="width: min(540px, 94vw)">
      <NTabs v-model:value="cmdTab" type="segment" size="small">
        <NTabPane name="search" tab="全局搜索">
          <GlobalSearchPanel :active="showCmdModal && cmdTab === 'search'" @navigate="navigateFromSearch" />
        </NTabPane>

        <NTabPane name="thought" tab="停放想法">
          <div style="display: flex; flex-direction: column; gap: 12px; padding-top: 8px">
            <NInput
              v-model:value="cmdThoughtText"
              type="textarea"
              :rows="3"
              maxlength="1000"
              placeholder="脑中突然冒出的想法、待办或情绪，先停放进停车场..."
            />
            <div class="flex-between">
              <div class="flex-row" style="gap: 6px">
                <NTag
                  v-for="c in [
                    { v: 'IDEA', l: '想法' },
                    { v: 'WORK', l: '工作' },
                    { v: 'LIFE', l: '生活' },
                    { v: 'MOOD', l: '情绪' },
                  ]"
                  :key="c.v"
                  checkable
                  :checked="cmdThoughtCat === c.v"
                  @update:checked="cmdThoughtCat = c.v"
                >
                  {{ c.l }}
                </NTag>
              </div>
              <NButton type="primary" :disabled="!cmdThoughtText.trim()" @click="submitCmdThought">
                存入停车场
              </NButton>
            </div>
          </div>
        </NTabPane>

        <NTabPane name="task" tab="新建主线任务">
          <div style="display: flex; flex-direction: column; gap: 12px; padding-top: 8px">
            <NInput
              v-model:value="cmdTaskTitle"
              maxlength="200"
              placeholder="输入今天能落地的最小主线行动..."
              @keyup.enter="submitCmdTask"
            />
            <NInput
              v-model:value="cmdTaskNote"
              maxlength="500"
              placeholder="完成标准（可选，例如：只改完 1 个核心项目）"
            />
            <div style="display: flex; justify-content: flex-end">
              <NButton type="primary" :disabled="!cmdTaskTitle.trim()" @click="submitCmdTask">
                加入今日聚焦
              </NButton>
            </div>
          </div>
        </NTabPane>

        <NTabPane name="nav" tab="跳转模块">
          <div class="grid-2" style="gap: 10px; padding-top: 8px">
            <button
              v-for="item in [
                { k: 'hub', t: '今日中枢', d: '主线聚焦、提醒条与停车场' },
                { k: 'work', t: '思维与工作', d: '里程碑、想法孵化、学习与求职' },
                { k: 'health', t: '健康与运动', d: '健康卡、就医档案与运动记录' },
                { k: 'finance', t: '财务与理财', d: '净资产曲线、自由跑道与订阅' },
                { k: 'life', t: '生活与热爱', d: '习惯矩阵、书影音馆与旅行足迹' },
                { k: 'review', t: '复盘与年鉴', d: '14天趋势、年度年鉴与备份导出' },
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
        </NTabPane>
      </NTabs>
    </NModal>

    <!-- 调整核心主线弹窗 (Naive UI NModal) -->
    <NModal v-model:show="showGoalModal" preset="card" title="调整当前阶段唯一主线" style="width: min(520px, 94vw)">
      <div style="display: flex; flex-direction: column; gap: 14px">
        <div>
          <label class="field-label">核心主线目标</label>
          <NInput
            v-model:value="goalForm.title"
            maxlength="120"
            placeholder="例如：拿下下一份 Java 后端核心开发 Offer"
          />
        </div>
        <div>
          <label class="field-label">边界守则（这段时间刻意“不做”的事）</label>
          <NInput
            v-model:value="goalForm.description"
            type="textarea"
            :rows="3"
            maxlength="500"
            placeholder="例如：未来 3 周冻结副业与新语言焦虑，专注推进简历与面试。"
          />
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
          <NButton @click="showGoalModal = false">取消</NButton>
          <NButton type="primary" :disabled="!goalForm.title.trim()" @click="saveGoal">保存主线</NButton>
        </div>
      </div>
    </NModal>

    <!-- 全局提醒与备忘中心抽屉 (V2.5) -->
    <ReminderDrawer
      ref="reminderDrawerRef"
      v-model:show="showReminderDrawer"
      :personal-reminders="personalReminders"
      :cross-reminders="reminders"
      :medications="medications"
      @create-reminder="handleCreateReminder"
      @update-reminder="handleUpdateReminder"
      @complete-reminder="handleCompleteReminder"
      @snooze-reminder="handleSnoozeReminder"
      @toggle-pin-reminder="handleTogglePinReminder"
      @delete-reminder="handleDeleteReminder"
      @toggle-dose="handleToggleDose"
      @navigate="switchView"
      @open-notify-settings="showNotifyModal = true"
    />

    <!-- 外部主动推送通道设置弹窗 (V3.1: 飞书 + 邮件) -->
    <NotificationSettingsModal v-model:show="showNotifyModal" />

    <!-- 一句话 AI 个人管家对话抽屉 (V3.3) -->
    <ButlerChatDrawer
      v-model:show="showButlerChat"
      @executed="loadAll"
      @navigate="switchView"
    />
  </div>
</template>

