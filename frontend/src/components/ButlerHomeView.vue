<script setup>
import { computed, nextTick, onMounted, ref } from 'vue'
import {
  NButton,
  NCheckbox,
  NInput,
  NModal,
  NTag,
  useMessage,
} from 'naive-ui'
import { api } from '../api/client'
import { ledgerApi } from '../api/ledger'

const CHAT_STORAGE_KEY = 'anchoros-butler-chat-v1'

const props = defineProps({
  goal: { type: Object, required: true },
  summary: { type: Object, default: () => ({}) },
  tasks: { type: Array, required: true },
  habitMatrix: { type: Object, required: true },
  todayReview: { type: Object, default: null },
  personalReminders: { type: Array, default: () => [] },
  medications: { type: Array, default: () => [] },
  butlerBriefing: { type: Object, default: null },
  butlerPatrolling: { type: Boolean, default: false },
})

const emit = defineEmits([
  'navigate',
  'open-module',
  'open-reminder-drawer',
  'open-cmd-modal',
  'butler-patrol',
  'dismiss-butler-alert',
  'open-evening-draft',
  'save-evening-review',
  'open-notify-settings',
  'open-rules-modal',
  'toggle-task',
  'create-task',
  'toggle-habit',
  'toggle-dose',
  'complete-reminder',
  'snooze-reminder',
  'quick-energy',
  'executed',
])

const message = useMessage()
const inputText = ref('')
const sending = ref(false)
const executingMap = ref({})
const executedMap = ref({})
const chatExpanded = ref(false)
const scrollRef = ref(null)
const quickTaskTitle = ref('')
const fabMenuOpen = ref(false)

// 月度收支概览 & 本周时间分布 (V3.8 Stage A)
const monthlyLedger = ref({ totalIncome: 0, totalExpense: 0, balance: 0 })
const focusStats = ref({ totalMinutes: 0, completedCount: 0, categoryStats: [] })
const timeColors = { 工作: '#2b7ff7', 学习: '#f59e0b', 生活: '#0ea96e', 运动: '#ef4444', 创作: '#8b5cf6' }

// 晚间收口弹窗
const showEveningModal = ref(false)
const eveningLoading = ref(false)
const eveningForm = ref({
  energyLevel: 4,
  progressNote: '',
  distractionNote: '',
})

const energyOptions = [
  { level: 1, label: '1 · 疲惫' },
  { level: 2, label: '2 · 偏乱' },
  { level: 3, label: '3 · 平稳' },
  { level: 4, label: '4 · 专注' },
  { level: 5, label: '5 · 极佳' },
]

function loadSavedMessages() {
  try {
    const raw = localStorage.getItem(CHAT_STORAGE_KEY)
    if (raw) {
      const parsed = JSON.parse(raw)
      if (Array.isArray(parsed) && parsed.length > 0) return parsed
    }
  } catch {}
  return []
}

const messages = ref(loadSavedMessages())

function persistMessages() {
  try {
    localStorage.setItem(CHAT_STORAGE_KEY, JSON.stringify(messages.value.slice(-30)))
  } catch {}
}

const quickPrompts = [
  '午饭花了32块，微信付的',
  '明天上午9点提醒我复查',
  '本月支出和余额是多少？',
  '阿莫西林还能吃几天？',
]

const greetingTitle = computed(() => {
  const h = new Date().getHours()
  if (h < 11) return '早安，开启清爽的一天'
  if (h < 14) return '中午好，记得劳逸结合'
  if (h < 19) return '下午好，稳住今天的核心'
  return '晚上好，准备温柔收口'
})

const alerts = computed(() => props.butlerBriefing?.alerts || [])
const careTips = computed(() => props.butlerBriefing?.careTips || [])

const pendingMeds = computed(() =>
  props.medications.filter(
    (m) => m.active && (m.slots || ['全天']).some((s) => !(m.todayTakenSlots || []).includes(s))
  )
)

const pendingReminders = computed(() =>
  props.personalReminders.filter((r) => r.status !== 'DONE').slice(0, 4)
)

const todoTasks = computed(() => props.tasks.filter((t) => t.status !== 'DONE'))
const doneTasks = computed(() => props.tasks.filter((t) => t.status === 'DONE'))
const taskPercent = computed(() => {
  if (!props.tasks.length) return 0
  return Math.round((doneTasks.value.length / props.tasks.length) * 100)
})

const pendingAttentionCount = computed(
  () => pendingReminders.value.length + alerts.value.length + (props.butlerBriefing?.pendingMedDosesToday || 0)
)

const todayDate = computed(() => {
  const dates = props.habitMatrix?.dates || []
  return dates.length ? dates[dates.length - 1] : new Date().toISOString().slice(0, 10)
})
const todayHabits = computed(() => props.habitMatrix?.habits || [])
const todayHabitsDone = computed(
  () => todayHabits.value.filter((h) => h.days?.[h.days.length - 1]).length
)
const currentEnergy = computed(() => props.todayReview?.energyLevel || 3)

const milestonePercent = computed(() => Number(props.summary?.milestonePercent || 0))
const ringCircumference = 2 * Math.PI * 34
const ringOffset = computed(
  () => ringCircumference - (Math.min(100, Math.max(0, milestonePercent.value)) / 100) * ringCircumference
)

function formatMoney(v) {
  return Number(v || 0).toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })
}

function levelTag(lv) {
  return { URGENT: 'error', WARNING: 'warning', INFO: 'info' }[lv] || 'default'
}

function levelLabel(lv) {
  return { URGENT: '急需关注', WARNING: '提醒', INFO: '建议' }[lv] || lv
}

function scrollToBottom() {
  nextTick(() => {
    if (scrollRef.value) {
      scrollRef.value.scrollTop = scrollRef.value.scrollHeight
    }
  })
}

const timeDonutSlices = computed(() => {
  const list = focusStats.value?.categoryStats || []
  const total = list.reduce((s, x) => s + Number(x.minutes || 0), 0)
  if (!total) return []
  const r = 34
  const c = 2 * Math.PI * r
  let off = 0
  return list.map((item, idx) => {
    const len = (Number(item.minutes || 0) / total) * c
    const slice = {
      ...item,
      color: timeColors[item.category] || ['#2b7ff7', '#f59e0b', '#0ea96e', '#ef4444', '#8b5cf6'][idx % 5],
      dasharray: `${len} ${c - len}`,
      dashoffset: -off,
    }
    off += len
    return slice
  })
})

async function loadMonthlyLedger() {
  try {
    const now = new Date()
    const m = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
    monthlyLedger.value = await ledgerApi.monthlyReport(m)
  } catch {}
  try {
    focusStats.value = await api.listFocusSessions('week')
  } catch {}
}

onMounted(loadMonthlyLedger)

async function sendMessage(preset = null) {
  const text = (preset ?? inputText.value).trim()
  if (!text || sending.value) return
  if (!preset) inputText.value = ''

  chatExpanded.value = true
  messages.value.push({
    id: `u-${Date.now()}`,
    role: 'user',
    text,
    actions: [],
  })
  persistMessages()
  scrollToBottom()

  sending.value = true
  try {
    const res = await api.chatWithButler(text)
    messages.value.push({
      id: `a-${Date.now()}`,
      role: 'assistant',
      mode: res.mode || 'LOCAL',
      text: res.reply || '已处理完成。',
      actions: res.actions || [],
    })
    persistMessages()
    scrollToBottom()
  } catch (err) {
    messages.value.push({
      id: `e-${Date.now()}`,
      role: 'assistant',
      mode: 'ERROR',
      text: `管家暂时开小差了：${err.message}`,
      actions: [],
    })
    persistMessages()
    scrollToBottom()
  } finally {
    sending.value = false
  }
}

function clearHistory() {
  messages.value = []
  persistMessages()
  chatExpanded.value = false
}

async function executeDraft(action) {
  if (!action || executingMap.value[action.id] || executedMap.value[action.id]) return
  executingMap.value = { ...executingMap.value, [action.id]: true }
  try {
    const res = await api.executeButlerAction(action.type, action.payload || {})
    executedMap.value = { ...executedMap.value, [action.id]: res.summary || '已执行' }
    message.success(res.summary || '已确认写入')
    emit('executed', res)
    loadMonthlyLedger()
  } catch (err) {
    message.error(err.message)
  } finally {
    executingMap.value = { ...executingMap.value, [action.id]: false }
  }
}

function triggerEveningDraft() {
  eveningLoading.value = true
  emit('open-evening-draft', (draft) => {
    eveningLoading.value = false
    if (draft) {
      eveningForm.value = {
        energyLevel: draft.suggestedEnergy ?? 4,
        progressNote: draft.draftProgressNote || '',
        distractionNote: draft.draftDistractionNote || '',
      }
      showEveningModal.value = true
    }
  })
}

function submitEveningReview() {
  emit('save-evening-review', {
    energyLevel: eveningForm.value.energyLevel,
    progressNote: eveningForm.value.progressNote,
    distractionNote: eveningForm.value.distractionNote,
  })
  showEveningModal.value = false
}

function addQuickTask() {
  const t = quickTaskTitle.value.trim()
  if (!t) return
  emit('create-task', { title: t, notes: '', originLabel: '今日速记' })
  quickTaskTitle.value = ''
}
</script>

<template>
  <div class="today-wrap">
    <!-- 顶部问候行 -->
    <div class="today-head">
      <div>
        <h2 class="today-title">{{ greetingTitle }}</h2>
        <div class="today-sub">
          {{ careTips[0] || `当前主线第 ${summary.mainlineDays || 1} 天 · 轻装上阵，先做最重要的 1 件事` }}
        </div>
      </div>
      <div class="today-head-ops">
        <NButton size="small" type="primary" secondary :loading="eveningLoading" @click="triggerEveningDraft">
          晚间收口
        </NButton>
        <NButton size="small" quaternary :loading="butlerPatrolling" @click="emit('butler-patrol')">
          巡检
        </NButton>
        <NButton size="small" quaternary @click="emit('open-rules-modal')">
          规则
        </NButton>
      </div>
    </div>

    <!-- 2 张清爽高对比 Hero 卡片（对标小程序首页） -->
    <div class="hero-pair">
      <div class="hero-card hero-green" @click="emit('open-module', 'board')">
        <div class="hero-top">
          <span class="hero-badge">🎯 今日推进</span>
          <span class="hero-hint">番茄专注 ›</span>
        </div>
        <div class="hero-num tnum">
          {{ doneTasks.length }}<span class="hero-den">/{{ tasks.length }}</span>
        </div>
        <div class="hero-foot tnum">
          已完成 {{ taskPercent }}% · 今日习惯 {{ todayHabitsDone }}/{{ todayHabits.length }}
        </div>
      </div>

      <div class="hero-card hero-blue" @click="emit('open-reminder-drawer')">
        <div class="hero-top">
          <span class="hero-badge">🔔 待处理事项</span>
          <span class="hero-hint">提醒中心 ›</span>
        </div>
        <div class="hero-num tnum">{{ pendingAttentionCount }}</div>
        <div class="hero-foot tnum">
          提醒 {{ pendingReminders.length }} · 预警 {{ alerts.length }} · 待服药 {{ butlerBriefing?.pendingMedDosesToday ?? 0 }}
        </div>
      </div>
    </div>

    <!-- 万能管家输入条（一句话托付 + 可折叠持久化对话流） -->
    <div class="omni-card">
      <div class="omni-input-row">
        <span class="omni-spark">✨</span>
        <NInput
          v-model:value="inputText"
          :bordered="false"
          placeholder="一句话吩咐管家：午饭花了32块、明天9点提醒复查、查本月支出或药量..."
          :disabled="sending"
          @keyup.enter="sendMessage()"
        />
        <NButton type="primary" size="small" :loading="sending" :disabled="!inputText.trim()" @click="sendMessage()">
          发送
        </NButton>
      </div>

      <div class="omni-chips">
        <button
          v-for="p in quickPrompts"
          :key="p"
          type="button"
          class="omni-chip"
          @click="sendMessage(p)"
        >
          {{ p }}
        </button>
        <button
          v-if="messages.length"
          type="button"
          class="omni-toggle"
          @click="chatExpanded = !chatExpanded"
        >
          {{ chatExpanded ? '收起对话' : `展开对话 (${messages.length})` }}
        </button>
      </div>

      <!-- 持久化对话展开区 -->
      <div v-if="chatExpanded && messages.length" class="omni-thread-wrap">
        <div ref="scrollRef" class="omni-thread">
          <div
            v-for="m in messages"
            :key="m.id"
            class="msg-row"
            :class="m.role === 'user' ? 'is-user' : 'is-butler'"
          >
            <div class="msg-bubble" :class="m.role === 'user' ? 'b-user' : 'b-butler'">
              <div class="msg-text">{{ m.text }}</div>
              <div v-if="m.actions && m.actions.length" class="draft-list">
                <div v-for="act in m.actions" :key="act.id" class="draft-card">
                  <div class="draft-top">
                    <NTag size="tiny" type="info" :bordered="false">{{ act.label }}</NTag>
                    <NButton
                      v-if="!executedMap[act.id]"
                      size="tiny"
                      type="primary"
                      :loading="Boolean(executingMap[act.id])"
                      @click="executeDraft(act)"
                    >
                      确认执行 ✓
                    </NButton>
                    <NTag v-else size="tiny" type="success" :bordered="false">✓ 已写入</NTag>
                  </div>
                  <div class="draft-sum">{{ act.summary }}</div>
                </div>
              </div>
            </div>
          </div>
        </div>
        <div style="display: flex; justify-content: flex-end; margin-top: 6px">
          <NButton size="tiny" text @click="clearHistory">清空对话记录</NButton>
        </div>
      </div>
    </div>

    <!-- 主内容两列清爽卡片 -->
    <div class="today-grid">
      <!-- 左列：今日待办 + 按需出现的提醒/吃药卡 -->
      <div class="col-stack">
        <!-- 1. 主动巡检预警（无预警自动隐藏） -->
        <div v-if="alerts.length" class="clean-card">
          <div class="card-head">
            <span class="card-title">管家主动提醒</span>
            <NTag size="tiny" type="warning" :bordered="false">{{ alerts.length }} 条</NTag>
          </div>
          <div class="row-stack">
            <div v-for="al in alerts" :key="al.id" class="soft-item">
              <div class="item-top">
                <div style="display: flex; align-items: center; gap: 6px; flex-wrap: wrap">
                  <NTag size="tiny" :type="levelTag(al.level)" :bordered="false">{{ levelLabel(al.level) }}</NTag>
                  <span class="item-title">{{ al.title }}</span>
                </div>
                <div style="display: flex; gap: 6px; flex-shrink: 0">
                  <button
                    v-if="al.targetView"
                    type="button"
                    class="mini-link"
                    @click="emit('navigate', al.targetView)"
                  >
                    处理
                  </button>
                  <button type="button" class="mini-muted" @click="emit('dismiss-butler-alert', al.id)">
                    忽略
                  </button>
                </div>
              </div>
              <div v-if="al.message" class="item-desc">{{ al.message }}</div>
            </div>
          </div>
        </div>

        <!-- 2. 今日待服药（全部打完自动隐藏） -->
        <div v-if="pendingMeds.length" class="clean-card">
          <div class="card-head">
            <span class="card-title">待服药打卡</span>
            <button type="button" class="card-link" @click="emit('open-module', 'health/medications')">
              全部用药 ›
            </button>
          </div>
          <div class="row-stack">
            <div v-for="m in pendingMeds" :key="m.id" class="soft-item">
              <div class="item-top" style="align-items: center">
                <div>
                  <span class="item-title">{{ m.drugName }}</span>
                  <span class="item-desc" style="margin-left: 6px">{{ m.dosage }}</span>
                </div>
                <div style="display: flex; gap: 6px; flex-wrap: wrap">
                  <NButton
                    v-for="slot in m.slots || ['全天']"
                    :key="slot"
                    size="tiny"
                    :type="(m.todayTakenSlots || []).includes(slot) ? 'primary' : 'default'"
                    :secondary="!(m.todayTakenSlots || []).includes(slot)"
                    @click="emit('toggle-dose', { planId: m.id, slot })"
                  >
                    {{ (m.todayTakenSlots || []).includes(slot) ? `✓ ${slot}` : `${slot} 打卡` }}
                  </NButton>
                </div>
              </div>
            </div>
          </div>
        </div>

        <!-- 3. 今日待办 -->
        <div class="clean-card">
          <div class="card-head">
            <span class="card-title">今日待办</span>
            <button type="button" class="card-link" @click="emit('open-module', 'board')">
              番茄看板 ›
            </button>
          </div>
          <div v-if="tasks.length" class="row-stack">
            <div v-for="t in [...todoTasks, ...doneTasks]" :key="t.id" class="check-row">
              <NCheckbox :checked="t.status === 'DONE'" @update:checked="emit('toggle-task', t.id)">
                <span :class="{ done: t.status === 'DONE' }">{{ t.title }}</span>
              </NCheckbox>
            </div>
          </div>
          <div v-else class="empty-tip">今天还没有待办，在下方随手加 1~3 件最重要的事</div>

          <div class="quick-add-row">
            <NInput
              v-model:value="quickTaskTitle"
              size="small"
              placeholder="+ 添加一件今日待办，回车保存"
              @keyup.enter="addQuickTask"
            />
            <NButton size="small" secondary type="primary" @click="addQuickTask">添加</NButton>
          </div>
        </div>

        <!-- 4. 待办提醒（无未完成提醒自动隐藏） -->
        <div v-if="pendingReminders.length" class="clean-card">
          <div class="card-head">
            <span class="card-title">近期提醒</span>
            <button type="button" class="card-link" @click="emit('open-reminder-drawer')">查看全部 ›</button>
          </div>
          <div class="row-stack">
            <div v-for="r in pendingReminders" :key="r.id" class="soft-item">
              <div class="item-top" style="align-items: center">
                <div>
                  <div class="item-title">{{ r.title }}</div>
                  <div class="item-desc tnum">{{ r.remindDate || '未设日期' }} {{ r.remindTime || '' }}</div>
                </div>
                <div style="display: flex; gap: 6px">
                  <NButton size="tiny" type="primary" secondary @click="emit('complete-reminder', r.id)">完成</NButton>
                  <NButton size="tiny" quaternary @click="emit('snooze-reminder', { id: r.id, days: 1 })">+1天</NButton>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 右列：本月收支 + 目标进度环 + 精力与习惯 -->
      <div class="col-stack">
        <!-- 1. 本月收支大字卡 -->
        <div class="clean-card">
          <div class="card-head">
            <span class="card-title">本月收支</span>
            <button type="button" class="card-link" @click="emit('open-module', 'finance/ledger')">
              查看详情 ›
            </button>
          </div>
          <div class="finance-pair">
            <div class="fin-col">
              <div class="fin-lbl">收入</div>
              <div class="fin-val income tnum">+¥{{ formatMoney(monthlyLedger.totalIncome) }}</div>
            </div>
            <div class="fin-divider" />
            <div class="fin-col">
              <div class="fin-lbl">支出</div>
              <div class="fin-val expense tnum">-¥{{ formatMoney(monthlyLedger.totalExpense) }}</div>
            </div>
          </div>
        </div>

        <!-- 2. 主线目标进度环 -->
        <div class="clean-card">
          <div class="card-head">
            <span class="card-title">核心目标进度</span>
            <button type="button" class="card-link" @click="emit('open-module', 'work/milestones')">
              拆解里程碑 ›
            </button>
          </div>
          <div class="goal-ring-row">
            <svg width="84" height="84" viewBox="0 0 84 84" style="flex-shrink: 0">
              <circle cx="42" cy="42" r="34" fill="none" stroke="var(--bg-subtle)" stroke-width="8" />
              <circle
                cx="42"
                cy="42"
                r="34"
                fill="none"
                stroke="var(--brand)"
                stroke-width="8"
                stroke-linecap="round"
                :stroke-dasharray="ringCircumference"
                :stroke-dashoffset="ringOffset"
                transform="rotate(-90 42 42)"
              />
              <text x="42" y="47" text-anchor="middle" font-size="16" font-weight="700" fill="currentColor">
                {{ milestonePercent }}%
              </text>
            </svg>
            <div style="min-width: 0; flex: 1">
              <div class="goal-name">{{ goal.title || '暂未设定核心目标' }}</div>
              <div class="item-desc" style="margin-top: 4px">
                已坚持 {{ summary.mainlineDays || 1 }} 天 · 点右侧进入拆解子步骤
              </div>
            </div>
          </div>
        </div>

        <!-- 3. 今日精力与习惯 -->
        <div class="clean-card">
          <div class="card-head">
            <span class="card-title">今日状态与习惯</span>
            <button type="button" class="card-link" @click="emit('open-module', 'life/habits')">
              习惯矩阵 ›
            </button>
          </div>
          <div class="energy-bar">
            <span class="item-desc">今日精力</span>
            <div style="display: flex; gap: 6px">
              <button
                v-for="lv in 5"
                :key="lv"
                type="button"
                class="energy-pill"
                :class="{ active: currentEnergy === lv }"
                @click="emit('quick-energy', lv)"
              >
                {{ lv }}
              </button>
            </div>
          </div>
          <div v-if="todayHabits.length" class="habit-pills">
            <button
              v-for="h in todayHabits"
              :key="h.id"
              type="button"
              class="habit-pill"
              :class="{ checked: h.days?.[h.days.length - 1] }"
              @click="emit('toggle-habit', { habitId: h.id, date: todayDate })"
            >
              {{ h.days?.[h.days.length - 1] ? `✓ ${h.name}` : h.name }}
              <span v-if="h.currentStreak >= 2" style="margin-left: 4px; opacity: 0.85; font-size: 11px">
                🔥{{ h.currentStreak }}天
              </span>
            </button>
          </div>
        </div>

        <!-- 4. 本周时间分布环形图 (V3.8 Stage A) -->
        <div class="clean-card">
          <div class="card-head">
            <span class="card-title">本周时间分布</span>
            <button type="button" class="card-link" @click="emit('open-module', 'board')">
              番茄专注 ›
            </button>
          </div>
          <div v-if="timeDonutSlices.length" class="goal-ring-row">
            <svg width="84" height="84" viewBox="0 0 84 84" style="flex-shrink: 0">
              <circle cx="42" cy="42" r="34" fill="none" stroke="var(--bg-subtle)" stroke-width="10" />
              <circle
                v-for="s in timeDonutSlices"
                :key="s.category"
                cx="42"
                cy="42"
                r="34"
                fill="none"
                :stroke="s.color"
                stroke-width="10"
                :stroke-dasharray="s.dasharray"
                :stroke-dashoffset="s.dashoffset"
                transform="rotate(-90 42 42)"
              />
              <text x="42" y="40" text-anchor="middle" font-size="14" font-weight="700" fill="currentColor">
                {{ focusStats.totalMinutes }}
              </text>
              <text x="42" y="53" text-anchor="middle" font-size="9.5" fill="var(--ink-3)">分钟</text>
            </svg>
            <div style="flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 6px">
              <div
                v-for="s in timeDonutSlices.slice(0, 4)"
                :key="s.category"
                style="display: flex; justify-content: space-between; align-items: center; font-size: 12.5px"
              >
                <span style="display: inline-flex; align-items: center; gap: 6px">
                  <span :style="{ width: '8px', height: '8px', borderRadius: '50%', background: s.color }"></span>
                  {{ s.category }}
                </span>
                <span class="muted tnum">{{ s.minutes }}分 · {{ s.percent }}%</span>
              </div>
            </div>
          </div>
          <div v-else class="empty-tip">本周暂无番茄专注记录，点击「番茄专注 ›」开启一轮计时</div>
        </div>
      </div>
    </div>

    <!-- 右下角悬浮快捷 + 按钮（参考小程序风格） -->
    <div class="fab-anchor">
      <div v-if="fabMenuOpen" class="fab-menu">
        <button type="button" class="fab-item" @click="fabMenuOpen = false; emit('open-module', 'finance/ledger')">
          💳 记一笔
        </button>
        <button type="button" class="fab-item" @click="fabMenuOpen = false; emit('open-reminder-drawer', true)">
          🔔 设提醒
        </button>
        <button type="button" class="fab-item" @click="fabMenuOpen = false; emit('open-cmd-modal', 'thought')">
          💡 记想法
        </button>
      </div>
      <button
        type="button"
        class="fab-btn"
        aria-label="快捷记录"
        @click="fabMenuOpen = !fabMenuOpen"
      >
        {{ fabMenuOpen ? '×' : '+' }}
      </button>
    </div>

    <!-- 晚间一键收口弹窗 -->
    <NModal v-model:show="showEveningModal" preset="card" title="晚间一键收口 · 今日复盘" style="width: min(500px, 94vw)">
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div style="display: flex; gap: 6px; flex-wrap: wrap">
          <NButton
            v-for="opt in energyOptions"
            :key="opt.level"
            size="small"
            :type="eveningForm.energyLevel === opt.level ? 'primary' : 'default'"
            :secondary="eveningForm.energyLevel !== opt.level"
            @click="eveningForm.energyLevel = opt.level"
          >
            {{ opt.label }}
          </NButton>
        </div>
        <NInput v-model:value="eveningForm.progressNote" type="textarea" :rows="3" placeholder="今日推进与收获..." />
        <NInput v-model:value="eveningForm.distractionNote" type="textarea" :rows="2" placeholder="耗能点与明日微调..." />
        <div style="display: flex; justify-content: flex-end; gap: 8px">
          <NButton @click="showEveningModal = false">取消</NButton>
          <NButton type="primary" @click="submitEveningReview">确认落库 ✓</NButton>
        </div>
      </div>
    </NModal>
  </div>
</template>

<style scoped>
.today-wrap {
  max-width: 980px;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding-bottom: 28px;
}
.today-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 12px;
  flex-wrap: wrap;
}
.today-title {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
  letter-spacing: -0.02em;
}
.today-sub {
  margin-top: 4px;
  font-size: 13px;
  color: var(--ink-3);
}
.today-head-ops {
  display: flex;
  gap: 6px;
}

/* 2 张渐变大卡片 */
.hero-pair {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}
.hero-card {
  border-radius: 18px;
  padding: 18px 20px;
  color: #ffffff;
  cursor: pointer;
  transition: transform 0.15s ease, box-shadow 0.15s ease;
  box-shadow: 0 8px 22px rgba(15, 23, 42, 0.08);
}
.hero-card:hover {
  transform: translateY(-2px);
}
.hero-green {
  background: linear-gradient(135deg, #10b981 0%, #059669 100%);
}
.hero-blue {
  background: linear-gradient(135deg, #3b82f6 0%, #2563eb 100%);
}
.hero-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  opacity: 0.94;
}
.hero-badge {
  font-weight: 600;
  white-space: nowrap;
}
.hero-hint {
  font-size: 12px;
  opacity: 0.86;
  white-space: nowrap;
  flex-shrink: 0;
}
.hero-num {
  margin-top: 10px;
  font-size: 32px;
  font-weight: 800;
  line-height: 1.1;
}
.hero-den {
  font-size: 18px;
  font-weight: 500;
  opacity: 0.82;
}
.hero-foot {
  margin-top: 8px;
  font-size: 12px;
  opacity: 0.9;
  line-height: 1.45;
}
@media (max-width: 520px) {
  .hero-pair {
    gap: 10px;
  }
  .hero-card {
    padding: 14px 14px;
    border-radius: 16px;
  }
  .hero-hint {
    display: none;
  }
  .hero-num {
    margin-top: 8px;
    font-size: 28px;
  }
  .hero-foot {
    font-size: 11.5px;
  }
}

/* 万能管家条 */
.omni-card {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 18px;
  padding: 12px 16px;
  box-shadow: var(--shadow-card);
}
.omni-input-row {
  display: flex;
  align-items: center;
  gap: 8px;
}
.omni-spark {
  font-size: 16px;
}
.omni-chips {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px solid var(--line);
}
.omni-chip {
  border: none;
  background: var(--bg-soft);
  color: var(--ink-2);
  font-size: 12px;
  padding: 4px 10px;
  border-radius: 999px;
  cursor: pointer;
}
.omni-chip:hover {
  background: var(--brand-soft);
  color: var(--brand-ink);
}
.omni-toggle {
  margin-left: auto;
  border: none;
  background: transparent;
  color: var(--brand);
  font-size: 12px;
  font-weight: 500;
  cursor: pointer;
}
.omni-thread-wrap {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--line);
}
.omni-thread {
  max-height: 280px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding-right: 4px;
}
.msg-row {
  display: flex;
}
.msg-row.is-user {
  justify-content: flex-end;
}
.msg-bubble {
  max-width: 85%;
  padding: 9px 13px;
  border-radius: 14px;
  font-size: 13px;
  line-height: 1.55;
  white-space: pre-wrap;
}
.b-user {
  background: var(--brand);
  color: #fff;
  border-bottom-right-radius: 4px;
}
.b-butler {
  background: var(--bg-soft);
  color: var(--ink-1);
  border-bottom-left-radius: 4px;
}
.draft-list {
  margin-top: 8px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.draft-card {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 10px;
  padding: 8px 10px;
}
.draft-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}
.draft-sum {
  margin-top: 4px;
  font-size: 12.5px;
}

/* 两列卡片网格 */
.today-grid {
  display: grid;
  grid-template-columns: 1.2fr 1fr;
  gap: 14px;
  align-items: start;
}
@media (max-width: 820px) {
  .today-grid {
    grid-template-columns: 1fr;
  }
}
.col-stack {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.clean-card {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 18px;
  padding: 16px 18px;
  box-shadow: var(--shadow-card);
}
.card-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}
.card-title {
  font-size: 15px;
  font-weight: 700;
}
.card-link {
  border: none;
  background: transparent;
  color: var(--brand);
  font-size: 12.5px;
  font-weight: 500;
  cursor: pointer;
}
.row-stack {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.soft-item {
  padding: 10px 12px;
  border-radius: 12px;
  background: var(--bg-soft);
}
.item-top {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 8px;
}
.item-title {
  font-size: 13.5px;
  font-weight: 500;
}
.item-desc {
  font-size: 12px;
  color: var(--ink-3);
  margin-top: 3px;
}
.mini-link {
  border: none;
  background: transparent;
  color: var(--brand);
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}
.mini-muted {
  border: none;
  background: transparent;
  color: var(--ink-3);
  font-size: 12px;
  cursor: pointer;
}
.check-row {
  padding: 8px 10px;
  border-radius: 10px;
  background: var(--bg-soft);
  font-size: 13.5px;
}
.check-row .done {
  text-decoration: line-through;
  color: var(--ink-3);
}
.empty-tip {
  font-size: 13px;
  color: var(--ink-3);
  padding: 6px 2px;
}
.quick-add-row {
  display: flex;
  gap: 8px;
  margin-top: 12px;
}

/* 本月收支大字卡 */
.finance-pair {
  display: flex;
  align-items: center;
  justify-content: space-around;
  padding: 8px 0;
}
.fin-col {
  text-align: center;
}
.fin-lbl {
  font-size: 12px;
  color: var(--ink-3);
}
.fin-val {
  margin-top: 6px;
  font-size: 20px;
  font-weight: 800;
}
.fin-val.income { color: #0ea96e; }
.fin-val.expense { color: #e03e3e; }
.fin-divider {
  width: 1px;
  height: 36px;
  background: var(--line);
}

/* 目标进度环 */
.goal-ring-row {
  display: flex;
  align-items: center;
  gap: 14px;
}
.goal-name {
  font-size: 14.5px;
  font-weight: 600;
  line-height: 1.4;
}

/* 精力与习惯 */
.energy-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}
.energy-pill {
  width: 30px;
  height: 30px;
  border-radius: 999px;
  border: 1px solid var(--line);
  background: var(--bg-soft);
  color: var(--ink-2);
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
}
.energy-pill.active {
  background: var(--brand);
  color: #fff;
  border-color: var(--brand);
}
.habit-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.habit-pill {
  border: 1px solid var(--line);
  background: var(--bg-soft);
  color: var(--ink-2);
  padding: 6px 12px;
  border-radius: 999px;
  font-size: 12.5px;
  cursor: pointer;
}
.habit-pill.checked {
  background: var(--brand-soft);
  color: var(--brand-ink);
  border-color: transparent;
  font-weight: 600;
}

/* 悬浮快捷加号 */
.fab-anchor {
  position: fixed;
  right: 26px;
  bottom: 26px;
  z-index: 80;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 10px;
}
@media (max-width: 960px) {
  .fab-anchor {
    right: 18px;
    bottom: 76px;
  }
}
.fab-menu {
  display: flex;
  flex-direction: column;
  gap: 6px;
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 14px;
  padding: 8px;
  box-shadow: 0 10px 28px rgba(15, 23, 42, 0.14);
}
.fab-item {
  border: none;
  background: transparent;
  color: var(--ink-1);
  padding: 8px 14px;
  border-radius: 10px;
  font-size: 13.5px;
  font-weight: 500;
  cursor: pointer;
  text-align: left;
  white-space: nowrap;
}
.fab-item:hover {
  background: var(--bg-soft);
}
.fab-btn {
  width: 52px;
  height: 52px;
  border-radius: 999px;
  border: none;
  background: linear-gradient(135deg, #10b981, #0ea96e);
  color: #fff;
  font-size: 28px;
  line-height: 1;
  cursor: pointer;
  box-shadow: 0 8px 20px rgba(14, 169, 110, 0.35);
  display: flex;
  align-items: center;
  justify-content: center;
  transition: transform 0.15s ease;
}
.fab-btn:hover {
  transform: scale(1.06);
}
</style>
