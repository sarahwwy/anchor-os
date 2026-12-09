<script setup>
import { computed, ref } from 'vue'
import { NAlert, NButton, NCard, NCheckbox, NEmpty, NInput, NProgress, NTag } from 'naive-ui'
import ButlerBriefingCard from './ButlerBriefingCard.vue'
import FocusStatsPanel from './FocusStatsPanel.vue'

const props = defineProps({
  goal: { type: Object, required: true },
  summary: { type: Object, required: true },
  tasks: { type: Array, required: true },
  thoughts: { type: Array, required: true },
  habitMatrix: { type: Object, required: true },
  todayReview: { type: Object, default: null },
  reminders: { type: Array, default: () => [] },
  personalReminders: { type: Array, default: () => [] },
  medications: { type: Array, default: () => [] },
  butlerBriefing: { type: Object, default: null },
  butlerPatrolling: { type: Boolean, default: false },
  timer: { type: Object, required: true },
  loading: { type: Boolean, default: false },
})

const emit = defineEmits([
  'navigate',
  'open-goal-modal',
  'open-reminder-drawer',
  'butler-patrol',
  'dismiss-butler-alert',
  'open-evening-draft',
  'save-evening-review',
  'open-notify-settings',
  'create-task',
  'toggle-task',
  'delete-task',
  'focus-task',
  'toggle-timer',
  'reset-timer',
  'create-thought',
  'promote-thought',
  'convert-thought-note',
  'update-thought-status',
  'toggle-habit',
  'toggle-dose',
  'complete-reminder',
  'snooze-reminder',
  'quick-energy',
])

const newTaskTitle = ref('')
const thoughtText = ref('')
const thoughtCategory = ref('IDEA')

const categories = [
  { value: 'IDEA', label: '想法' },
  { value: 'WORK', label: '工作' },
  { value: 'LIFE', label: '生活' },
  { value: 'MOOD', label: '情绪' },
]

const energyLabels = ['', '疲惫', '偏乱', '平稳', '专注', '极佳']

const doneCount = computed(() => props.tasks.filter((t) => t.status === 'DONE').length)
const totalCount = computed(() => props.tasks.length)
const todoCount = computed(() => totalCount.value - doneCount.value)
const progressPercent = computed(() =>
  totalCount.value === 0 ? 0 : Math.round((doneCount.value / totalCount.value) * 100)
)

const parkedThoughts = computed(() => props.thoughts.filter((t) => t.status === 'PARKED'))
const activeMedications = computed(() => props.medications.filter((m) => m.active))
const topPendingPersonalReminders = computed(() =>
  props.personalReminders.filter((r) => r.status !== 'DONE').slice(0, 3)
)
const nonPersonalCrossReminders = computed(() =>
  props.reminders.filter((r) => r.type !== 'PERSONAL').slice(0, 3)
)

const todayDate = computed(() => {
  const dates = props.habitMatrix?.dates || []
  return dates.length ? dates[dates.length - 1] : null
})
const todayHabits = computed(() => props.habitMatrix?.habits || [])
const todayHabitsDoneCount = computed(
  () => todayHabits.value.filter((h) => h.days?.[h.days.length - 1]).length
)

const activeTimerTask = computed(() => {
  return (
    props.tasks.find((t) => t.id === props.timer.taskId) ||
    props.tasks.find((t) => t.status === 'TODO') ||
    props.tasks[0] ||
    null
  )
})

const timerDisplay = computed(() => {
  const m = Math.floor(props.timer.left / 60)
  const s = props.timer.left % 60
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
})

const timerPercent = computed(() => {
  if (!props.timer.total) return 0
  return Math.round(((props.timer.total - props.timer.left) / props.timer.total) * 100)
})

const currentEnergy = computed(() => props.todayReview?.energyLevel || 3)

function catLabel(c) {
  return { IDEA: '想法', WORK: '工作', LIFE: '生活', MOOD: '情绪' }[c] || c
}

function catTagType(c) {
  return { IDEA: 'warning', WORK: 'info', LIFE: 'success', MOOD: 'error' }[c] || 'default'
}

function reminderTagType(type) {
  return { MEDICAL: 'error', COOLING: 'warning', TRAVEL: 'success', SUBSCRIPTION: 'info', PERSONAL: 'info' }[type] || 'default'
}

function formatDaysLeft(days) {
  if (days < 0) return `已过 ${Math.abs(days)} 天`
  if (days === 0) return '今天'
  return `${days} 天后`
}

function formatTime(iso) {
  if (!iso) return ''
  const d = new Date(iso)
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getMonth() + 1}/${d.getDate()} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}

function handleAddTask() {
  const title = newTaskTitle.value.trim()
  if (!title) return
  emit('create-task', { title, notes: '', originLabel: '今日规划' })
  newTaskTitle.value = ''
}

function handleCreateThought() {
  const content = thoughtText.value.trim()
  if (!content) return
  emit('create-thought', { content, category: thoughtCategory.value })
  thoughtText.value = ''
}

function handleThoughtKeydown(e) {
  if ((e.metaKey || e.ctrlKey) && e.key === 'Enter') {
    e.preventDefault()
    handleCreateThought()
  }
}
</script>

<template>
  <div class="section-stack">
    <!-- V3.8 Stage A: 自定义番茄钟与专注时间分布统计 -->
    <FocusStatsPanel :tasks="tasks" />

    <!-- V3.0 个人管家今日简报 & 规则预警 & 晚间一键收口 -->
    <ButlerBriefingCard
      :briefing="butlerBriefing"
      :patrolling="butlerPatrolling"
      @patrol="emit('butler-patrol')"
      @dismiss-alert="(id) => emit('dismiss-butler-alert', id)"
      @navigate="(d) => emit('navigate', d)"
      @open-evening-draft="(cb) => emit('open-evening-draft', cb)"
      @save-evening-review="(p) => emit('save-evening-review', p)"
      @open-notify-settings="emit('open-notify-settings')"
    />

    <!-- 顶部唯一核心主线锚点横幅 -->
    <section class="panel-soft p-banner" aria-label="当前唯一核心主线">
      <div class="flex-between-start">
        <div style="flex: 1; min-width: 240px">
          <div class="flex-row" style="margin-bottom: 8px">
            <NTag size="small" type="info" :bordered="false">当前唯一主线</NTag>
            <span class="muted tnum" style="font-size: 12.5px">
              已坚持第 {{ summary.mainlineDays }} 天
              <template v-if="goal.targetDate"> · 节点 {{ goal.targetDate }}</template>
            </span>
          </div>
          <h2 style="margin: 0 0 6px; font-size: 20px; font-weight: 600; line-height: 1.35; letter-spacing: -0.01em">
            {{ goal.title || '正在加载核心主线...' }}
          </h2>
          <p v-if="goal.description" class="secondary" style="margin: 0; font-size: 13.5px; max-width: 720px">
            {{ goal.description }}
          </p>
        </div>

        <div class="flex-row" style="flex-shrink: 0">
          <NButton size="small" @click="emit('navigate', 'work')">
            里程碑 {{ summary.milestonePercent }}%
          </NButton>
          <NButton id="edit-goal-btn" size="small" @click="emit('open-goal-modal')">调整主线</NButton>
        </div>
      </div>

      <div
        class="flex-between"
        style="margin-top: 16px; padding-top: 14px; border-top: 1px solid var(--line); font-size: 12.5px"
      >
        <div class="flex-row" style="flex: 1; min-width: 220px; gap: 12px">
          <span class="muted">主线进度</span>
          <NProgress
            type="line"
            :percentage="summary.milestonePercent"
            :show-indicator="false"
            :height="6"
            style="flex: 1"
          />
          <span class="tnum" style="font-weight: 500">
            {{ summary.milestoneDoneSteps }}/{{ summary.milestoneTotalSteps }} 步
          </span>
        </div>

        <div class="flex-row tnum secondary" style="gap: 14px">
          <span>
            面试推进 <strong style="color: var(--ink-1)">{{ summary.interviewingJobs }}</strong>
          </span>
          <span>
            已获意向 <strong style="color: var(--ok-ink)">{{ summary.offerJobs }}</strong>
          </span>
          <NButton text type="primary" size="small" @click="emit('navigate', 'pipeline')">打开看板 →</NButton>
        </div>
      </div>
    </section>

    <!-- 主动提醒与今日用药备忘面板 -->
    <NCard :bordered="true" content-style="padding: 16px 18px;" aria-label="今日提醒与用药备忘">
      <div class="flex-between" style="margin-bottom: 12px; gap: 8px; flex-wrap: wrap">
        <div class="flex-row" style="gap: 8px">
          <strong style="font-size: 14.5px">今日提醒与用药备忘</strong>
          <NTag v-if="activeMedications.length" size="tiny" type="error" :bordered="false" class="tnum">
            在服药 {{ activeMedications.length }} 种
          </NTag>
          <NTag size="tiny" type="info" :bordered="false" class="tnum">
            待办备忘 {{ personalReminders.filter((r) => r.status !== 'DONE').length }} 条
          </NTag>
        </div>
        <div class="flex-row" style="gap: 8px">
          <NButton size="tiny" secondary type="primary" @click="emit('open-reminder-drawer', true)">
            + 记一条备忘
          </NButton>
          <NButton text size="tiny" type="primary" @click="emit('open-reminder-drawer', false)">
            打开提醒中心 →
          </NButton>
        </div>
      </div>

      <!-- 今日用药快速打卡 -->
      <div
        v-if="activeMedications.length > 0"
        style="display: flex; flex-direction: column; gap: 8px; margin-bottom: 12px; padding-bottom: 12px; border-bottom: 1px solid var(--line)"
      >
        <div
          v-for="m in activeMedications"
          :key="m.id"
          class="panel-soft flex-between"
          style="padding: 8px 12px; gap: 10px; flex-wrap: wrap"
        >
          <div style="min-width: 220px; flex: 1">
            <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
              <NTag size="tiny" type="error" :bordered="false">用药</NTag>
              <strong style="font-size: 13.5px">{{ m.drugName }}</strong>
              <span class="muted" style="font-size: 12px">{{ m.dosage }} · {{ m.frequency }}</span>
            </div>
            <div v-if="m.timingNote" class="secondary" style="font-size: 12px; margin-top: 2px">
              {{ m.timingNote }}
            </div>
          </div>
          <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
            <NButton
              v-for="slot in m.slots || ['全天']"
              :key="slot"
              size="tiny"
              :type="(m.todayTakenSlots || []).includes(slot) ? 'primary' : 'default'"
              :secondary="!(m.todayTakenSlots || []).includes(slot)"
              @click="emit('toggle-dose', { planId: m.id, slot })"
            >
              {{ (m.todayTakenSlots || []).includes(slot) ? `✓ ${slot} 已吃` : `${slot} 打卡` }}
            </NButton>
          </div>
        </div>
      </div>

      <!-- 置顶/近期个人提醒（可一键完成/延后） + 跨模块提醒 -->
      <div style="display: flex; flex-direction: column; gap: 6px">
        <div
          v-for="r in topPendingPersonalReminders"
          :key="r.id"
          class="row-item flex-between"
          style="padding: 6px 10px; gap: 8px; flex-wrap: wrap"
        >
          <div class="flex-row" style="gap: 8px; min-width: 0; flex: 1">
            <NTag size="tiny" :type="r.priority === 'HIGH' ? 'error' : 'info'" :bordered="false">
              {{ r.pinned ? '置顶备忘' : '提醒' }}
            </NTag>
            <span style="font-size: 13px; font-weight: 500; overflow: hidden; text-overflow: ellipsis; white-space: nowrap">
              {{ r.title }}
            </span>
            <span v-if="r.remindDate" class="muted tnum" style="font-size: 12px">
              {{ r.remindDate }}{{ r.remindTime ? ` ${r.remindTime}` : '' }}
            </span>
          </div>
          <div class="flex-row" style="gap: 4px; flex-shrink: 0">
            <NButton size="tiny" type="primary" secondary @click="emit('complete-reminder', r.id)">✓ 完成</NButton>
            <NButton v-if="r.remindDate" size="tiny" quaternary @click="emit('snooze-reminder', { id: r.id, days: 1 })">+1天</NButton>
          </div>
        </div>

        <div v-if="nonPersonalCrossReminders.length > 0" class="flex-row" style="gap: 8px; flex-wrap: wrap; padding-top: 4px">
          <button
            v-for="(r, idx) in nonPersonalCrossReminders"
            :key="`${r.type}-${idx}`"
            type="button"
            class="row-item"
            style="
              display: inline-flex;
              align-items: center;
              gap: 6px;
              padding: 4px 10px;
              border-radius: 999px;
              border: 1px solid var(--line);
              background: var(--bg-canvas);
              font-size: 12px;
              cursor: pointer;
            "
            @click="emit('navigate', r.type === 'COOLING' ? 'mind' : r.domain)"
          >
            <NTag size="tiny" :type="reminderTagType(r.type)" :bordered="false">{{ r.tag }}</NTag>
            <span>{{ r.title }}</span>
            <span class="muted tnum" style="font-size: 11.5px">{{ formatDaysLeft(r.daysLeft) }}</span>
          </button>
        </div>
      </div>
    </NCard>

    <!-- 非对称双栏主工作区 -->
    <div class="hub-grid">
      <!-- 左侧主栏：今日聚焦 + 番茄专注 + 生活基本盘 -->
      <div class="section-stack" style="gap: 20px">
        <NCard :bordered="true" content-style="padding: 20px;">
          <div class="flex-between" style="margin-bottom: 12px">
            <div>
              <h3 style="margin: 0; font-size: 15.5px; font-weight: 600">今日聚焦</h3>
              <p class="muted" style="margin: 2px 0 0; font-size: 12.5px">每天只定 1~3 件具体可落地的小动作</p>
            </div>
            <NTag size="small" type="info" :bordered="false" class="tnum">
              {{ doneCount }} / {{ totalCount }} 已完成
            </NTag>
          </div>

          <NProgress
            type="line"
            :percentage="progressPercent"
            :show-indicator="false"
            :height="5"
            style="margin-bottom: 16px"
          />

          <NAlert v-if="todoCount > 3" type="warning" :bordered="false" style="margin-bottom: 14px">
            今天未完成项已超过 3 件，建议先挑最轻的一件启动专注，其余念头放进右侧停车场。
          </NAlert>

          <!-- 极简内嵌番茄专注条 -->
          <div class="panel-soft" style="padding: 12px 14px; margin-bottom: 16px">
            <div class="flex-between">
              <div style="flex: 1; min-width: 180px">
                <div class="flex-row muted" style="font-size: 12px; gap: 8px">
                  <span>当前专注</span>
                  <span v-if="timer.running" style="color: var(--brand-ink); font-weight: 500">计时中</span>
                </div>
                <div
                  style="
                    font-size: 13.5px;
                    font-weight: 500;
                    margin-top: 2px;
                    overflow: hidden;
                    text-overflow: ellipsis;
                    white-space: nowrap;
                  "
                >
                  {{ activeTimerTask ? activeTimerTask.title : '添加一条任务开始专注' }}
                </div>
              </div>

              <div class="flex-row" style="flex-shrink: 0">
                <span class="tnum" style="font-size: 20px; font-weight: 600; margin-right: 4px">{{ timerDisplay }}</span>
                <NButton
                  size="small"
                  :type="timer.running ? 'default' : 'primary'"
                  @click="emit('toggle-timer', activeTimerTask?.id || null)"
                >
                  {{ timer.running ? '暂停' : '开始专注' }}
                </NButton>
                <NButton size="small" quaternary @click="emit('reset-timer')">重置</NButton>
              </div>
            </div>
            <NProgress
              type="line"
              :percentage="timerPercent"
              :show-indicator="false"
              :height="4"
              style="margin-top: 10px"
            />
          </div>

          <!-- 添加今日聚焦任务 -->
          <div style="display: flex; gap: 8px; margin-bottom: 14px">
            <NInput
              v-model:value="newTaskTitle"
              placeholder="+ 添加今日聚焦任务，回车确认..."
              maxlength="180"
              @keyup.enter="handleAddTask"
            />
            <NButton :disabled="!newTaskTitle.trim()" @click="handleAddTask">添加</NButton>
          </div>

          <!-- 任务列表 -->
          <div v-if="loading && tasks.length === 0" class="empty-box">正在加载今日聚焦任务...</div>
          <NEmpty
            v-else-if="tasks.length === 0"
            description="今日暂无聚焦任务，可从上方添加或从右侧停车场一键提拔"
            style="padding: 20px 0"
          />
          <div v-else>
            <div
              v-for="(t, idx) in tasks"
              :key="t.id"
              class="row-item"
              :style="{
                padding: '12px 10px',
                display: 'flex',
                alignItems: 'flex-start',
                gap: '12px',
                borderTop: idx > 0 ? '1px solid var(--line)' : 'none',
              }"
            >
              <NCheckbox
                :checked="t.status === 'DONE'"
                style="margin-top: 2px"
                @update:checked="emit('toggle-task', t.id)"
              />

              <div style="flex: 1; min-width: 0">
                <div
                  :style="{
                    fontSize: '14px',
                    fontWeight: 500,
                    textDecoration: t.status === 'DONE' ? 'line-through' : 'none',
                    color: t.status === 'DONE' ? 'var(--ink-3)' : 'var(--ink-1)',
                    wordBreak: 'break-word',
                  }"
                >
                  {{ t.title }}
                </div>
                <div v-if="t.notes" class="muted" style="font-size: 12.5px; margin-top: 2px">{{ t.notes }}</div>
                <div class="flex-row muted" style="font-size: 12px; margin-top: 6px">
                  <NTag size="tiny" :bordered="false">
                    {{ t.originLabel || (t.sourceThoughtId ? '停车场' : '今日规划') }}
                  </NTag>
                  <span class="tnum">番茄 {{ t.completedPomodoros || 0 }}/{{ t.estimatedPomodoros || 1 }}</span>
                </div>
              </div>

              <div class="flex-row" style="gap: 4px; flex-shrink: 0">
                <NButton
                  v-if="t.status !== 'DONE'"
                  size="tiny"
                  quaternary
                  :type="timer.taskId === t.id && timer.running ? 'primary' : 'default'"
                  @click="emit('focus-task', t.id)"
                >
                  {{ timer.taskId === t.id && timer.running ? '专注中' : '专注' }}
                </NButton>
                <NButton size="tiny" quaternary aria-label="删除任务" @click="emit('delete-task', t.id)">
                  ✕
                </NButton>
              </div>
            </div>
          </div>
        </NCard>

        <!-- 今日生活基本盘微行 -->
        <NCard :bordered="true" content-style="padding: 18px 20px;">
          <div class="flex-between" style="margin-bottom: 12px">
            <div class="flex-row">
              <h3 style="margin: 0; font-size: 14.5px; font-weight: 600">今日生活基本盘</h3>
              <span class="muted tnum" style="font-size: 12px">
                {{ todayHabitsDoneCount }}/{{ todayHabits.length }}
              </span>
            </div>
            <NButton text type="primary" size="small" @click="emit('navigate', 'life')">7天节律 →</NButton>
          </div>

          <div v-if="todayHabits.length === 0" class="muted" style="font-size: 13px">
            还没有添加习惯项，可前往「生活节律」新增。
          </div>
          <div v-else class="flex-row">
            <NButton
              v-for="h in todayHabits"
              :key="h.id"
              size="small"
              :type="h.days?.[h.days.length - 1] ? 'success' : 'default'"
              :secondary="Boolean(h.days?.[h.days.length - 1])"
              @click="emit('toggle-habit', { habitId: h.id, date: todayDate })"
            >
              {{ h.days?.[h.days.length - 1] ? '✓' : '○' }} {{ h.name }}
            </NButton>
          </div>
        </NCard>
      </div>

      <!-- 右侧辅栏：想法停车场 + 今日精力速记 -->
      <div class="section-stack" style="gap: 20px">
        <NCard :bordered="true" content-style="padding: 20px;">
          <div class="flex-between" style="margin-bottom: 14px">
            <div>
              <h3 style="margin: 0; font-size: 15.5px; font-weight: 600">想法停车场</h3>
              <p class="muted" style="margin: 2px 0 0; font-size: 12.5px">临时杂念先存这里，不打断主线</p>
            </div>
            <NButton text type="primary" size="small" @click="emit('navigate', 'mind')">
              全部 ({{ parkedThoughts.length }}) →
            </NButton>
          </div>

          <!-- 1秒速记框 -->
          <div style="padding-bottom: 14px; margin-bottom: 14px; border-bottom: 1px solid var(--line)">
            <NInput
              v-model:value="thoughtText"
              type="textarea"
              :rows="2"
              maxlength="1000"
              placeholder="输入脑中的灵感、待办或情绪（⌘/Ctrl + Enter 存入）..."
              @keydown="handleThoughtKeydown"
            />
            <div class="flex-between" style="margin-top: 10px">
              <div class="flex-row" style="gap: 4px">
                <NTag
                  v-for="c in categories"
                  :key="c.value"
                  size="small"
                  checkable
                  :checked="thoughtCategory === c.value"
                  @update:checked="thoughtCategory = c.value"
                >
                  {{ c.label }}
                </NTag>
              </div>
              <NButton type="primary" size="small" :disabled="!thoughtText.trim()" @click="handleCreateThought">
                存入
              </NButton>
            </div>
          </div>

          <!-- 停车场预览列表 -->
          <NEmpty
            v-if="parkedThoughts.length === 0"
            description="停车场已清空，专注当前主线吧"
            style="padding: 16px 0"
          />
          <div v-else style="display: flex; flex-direction: column; gap: 10px; max-height: 380px; overflow-y: auto">
            <article v-for="th in parkedThoughts" :key="th.id" class="panel-soft" style="padding: 13px 14px">
              <div class="flex-between" style="margin-bottom: 6px">
                <NTag size="small" :type="catTagType(th.category)" :bordered="false">
                  {{ catLabel(th.category) }}
                </NTag>
                <span class="muted" style="font-size: 12px">{{ formatTime(th.createdAt) }}</span>
              </div>
              <p style="margin: 0 0 10px; font-size: 13.5px; line-height: 1.55; white-space: pre-wrap">
                {{ th.content }}
              </p>
              <div class="flex-row" style="justify-content: flex-end; gap: 6px">
                <NButton size="tiny" @click="emit('promote-thought', th.id)">转今日任务</NButton>
                <NButton size="tiny" @click="emit('convert-thought-note', th.id)">转知识卡</NButton>
                <NButton
                  size="tiny"
                  quaternary
                  @click="emit('update-thought-status', { id: th.id, status: 'DROPPED' })"
                >
                  放下
                </NButton>
              </div>
            </article>
          </div>
        </NCard>

        <!-- 今日精力快速打点 -->
        <NCard :bordered="true" content-style="padding: 18px 20px;">
          <div class="flex-between" style="margin-bottom: 12px">
            <div>
              <h3 style="margin: 0; font-size: 14.5px; font-weight: 600">今日精力状态</h3>
              <p class="muted" style="margin: 2px 0 0; font-size: 12px">
                当前评分：{{ currentEnergy }} / 5（{{ energyLabels[currentEnergy] }}）
              </p>
            </div>
            <NButton size="small" @click="emit('navigate', 'review')">写复盘</NButton>
          </div>
          <div class="energy-grid-5">
            <NButton
              v-for="lv in 5"
              :key="lv"
              size="small"
              :type="currentEnergy === lv ? 'primary' : 'default'"
              :secondary="currentEnergy === lv"
              style="height: auto; padding: 8px 4px"
              @click="emit('quick-energy', lv)"
            >
              <div style="display: flex; flex-direction: column; align-items: center; line-height: 1.3">
                <span class="tnum" style="font-weight: 600">{{ lv }}</span>
                <span style="font-size: 12px">{{ energyLabels[lv] }}</span>
              </div>
            </NButton>
          </div>
        </NCard>
      </div>
    </div>
  </div>
</template>
