<script setup>
import { computed, ref } from 'vue'

const props = defineProps({
  goal: { type: Object, required: true },
  summary: { type: Object, required: true },
  tasks: { type: Array, required: true },
  thoughts: { type: Array, required: true },
  habitMatrix: { type: Object, required: true },
  todayReview: { type: Object, default: null },
  timer: { type: Object, required: true },
  loading: { type: Boolean, default: false },
})

const emit = defineEmits([
  'navigate',
  'open-goal-modal',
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
    <!-- 顶部唯一核心主线锚点横幅 -->
    <section class="panel-soft p-banner" aria-label="当前唯一核心主线">
      <div class="flex-between-start">
        <div style="flex: 1; min-width: 240px">
          <div class="flex-row" style="margin-bottom: 8px">
            <span class="tag tag-WORK">当前唯一主线</span>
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
          <button type="button" class="btn btn-default btn-sm" @click="emit('navigate', 'work')">
            里程碑 {{ summary.milestonePercent }}%
          </button>
          <button id="edit-goal-btn" type="button" class="btn btn-default btn-sm" @click="emit('open-goal-modal')">
            调整主线
          </button>
        </div>
      </div>

      <div
        class="flex-between"
        style="margin-top: 16px; padding-top: 14px; border-top: 1px solid var(--line); font-size: 12.5px"
      >
        <div class="flex-row" style="flex: 1; min-width: 220px; gap: 12px">
          <span class="muted">主线进度</span>
          <div class="progress-track progress-track-hover" style="flex: 1">
            <div class="progress-fill" :style="{ width: `${summary.milestonePercent}%` }"></div>
          </div>
          <span class="tnum" style="font-weight: 500">
            {{ summary.milestoneDoneSteps }}/{{ summary.milestoneTotalSteps }} 步
          </span>
        </div>

        <div class="flex-row tnum secondary" style="gap: 16px">
          <span>
            面试推进 <strong style="color: var(--ink-1)">{{ summary.interviewingJobs }}</strong>
          </span>
          <span>
            已获意向 <strong style="color: var(--ok-ink)">{{ summary.offerJobs }}</strong>
          </span>
          <button
            type="button"
            class="btn btn-ghost btn-sm"
            style="color: var(--brand-ink); padding: 4px 8px"
            @click="emit('navigate', 'pipeline')"
          >
            打开看板 →
          </button>
        </div>
      </div>
    </section>

    <!-- 非对称双栏主工作区 -->
    <div class="hub-grid">
      <!-- 左侧主栏：今日聚焦 + 番茄专注 + 生活基本盘 -->
      <div class="section-stack" style="gap: 20px">
        <section class="card p-card" aria-label="今日聚焦任务">
          <div class="flex-between" style="margin-bottom: 12px">
            <div>
              <h3 style="margin: 0; font-size: 15.5px; font-weight: 600">今日聚焦</h3>
              <p class="muted" style="margin: 2px 0 0; font-size: 12.5px">每天只定 1~3 件具体可落地的小动作</p>
            </div>
            <span class="tag tag-WORK tnum">{{ doneCount }} / {{ totalCount }} 已完成</span>
          </div>

          <div
            class="progress-track"
            style="margin-bottom: 16px"
            role="progressbar"
            :aria-valuenow="progressPercent"
            aria-valuemin="0"
            aria-valuemax="100"
          >
            <div class="progress-fill" :style="{ width: `${progressPercent}%` }"></div>
          </div>

          <div v-if="todoCount > 3" class="nudge-box">
            今天未完成项已超过 3 件，建议先挑最轻的一件启动专注，其余念头放进右侧停车场。
          </div>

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
                <button
                  type="button"
                  class="btn btn-sm"
                  :class="timer.running ? 'btn-default' : 'btn-primary'"
                  @click="emit('toggle-timer', activeTimerTask?.id || null)"
                >
                  {{ timer.running ? '暂停' : '开始专注' }}
                </button>
                <button type="button" class="btn btn-ghost btn-sm" @click="emit('reset-timer')">重置</button>
              </div>
            </div>
            <div class="progress-track progress-track-hover" style="margin-top: 10px; height: 4px">
              <div class="progress-fill" :style="{ width: `${timerPercent}%` }"></div>
            </div>
          </div>

          <!-- 添加今日聚焦任务 -->
          <form style="display: flex; gap: 8px; margin-bottom: 14px" @submit.prevent="handleAddTask">
            <input
              id="focus-task-input"
              v-model="newTaskTitle"
              type="text"
              class="field field-filled"
              placeholder="+ 添加今日聚焦任务，回车确认..."
              maxlength="180"
            />
            <button id="add-task-btn" type="submit" class="btn btn-default" :disabled="!newTaskTitle.trim()">
              添加
            </button>
          </form>

          <!-- 任务列表 -->
          <div v-if="loading && tasks.length === 0" class="empty-box">正在加载今日聚焦任务...</div>
          <div v-else-if="tasks.length === 0" class="empty-box">
            今日暂无聚焦任务，可从上方添加或从右侧停车场一键提拔。
          </div>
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
              <button
                type="button"
                class="check-circle"
                :class="{ done: t.status === 'DONE' }"
                :aria-label="t.status === 'DONE' ? '标记为未完成' : '标记为已完成'"
                @click="emit('toggle-task', t.id)"
              >
                <svg v-if="t.status === 'DONE'" width="11" height="11" viewBox="0 0 16 16" fill="none">
                  <path
                    d="M3.2 8.4L6.4 11.6L13 4.8"
                    stroke="currentColor"
                    stroke-width="2.3"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                  />
                </svg>
              </button>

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
                  <span
                    style="padding: 1px 6px; border-radius: 5px; background: var(--bg-subtle); color: var(--ink-2)"
                  >
                    {{ t.originLabel || (t.sourceThoughtId ? '停车场' : '今日规划') }}
                  </span>
                  <span class="tnum">番茄 {{ t.completedPomodoros || 0 }}/{{ t.estimatedPomodoros || 1 }}</span>
                </div>
              </div>

              <div class="flex-row" style="gap: 4px; flex-shrink: 0">
                <button
                  v-if="t.status !== 'DONE'"
                  type="button"
                  class="btn btn-ghost btn-sm"
                  :style="{
                    color: timer.taskId === t.id && timer.running ? 'var(--brand-ink)' : 'var(--ink-2)',
                  }"
                  @click="emit('focus-task', t.id)"
                >
                  {{ timer.taskId === t.id && timer.running ? '专注中' : '专注' }}
                </button>
                <button
                  type="button"
                  class="btn btn-ghost btn-sm muted"
                  aria-label="删除任务"
                  @click="emit('delete-task', t.id)"
                >
                  ✕
                </button>
              </div>
            </div>
          </div>
        </section>

        <!-- 今日生活基本盘微行 -->
        <section class="card p-card" aria-label="今日生活基本盘">
          <div class="flex-between" style="margin-bottom: 12px">
            <div class="flex-row">
              <h3 style="margin: 0; font-size: 14.5px; font-weight: 600">今日生活基本盘</h3>
              <span class="muted tnum" style="font-size: 12px">
                {{ todayHabitsDoneCount }}/{{ todayHabits.length }}
              </span>
            </div>
            <button
              type="button"
              class="btn btn-ghost btn-sm"
              style="color: var(--brand-ink)"
              @click="emit('navigate', 'life')"
            >
              7天节律 →
            </button>
          </div>

          <div v-if="todayHabits.length === 0" class="muted" style="font-size: 13px">
            还没有添加习惯项，可前往「生活节律」新增。
          </div>
          <div v-else class="flex-row">
            <button
              v-for="h in todayHabits"
              :key="h.id"
              type="button"
              class="btn btn-sm"
              :style="{
                padding: '6px 12px',
                borderRadius: '8px',
                background: h.days?.[h.days.length - 1] ? 'var(--ok-soft)' : 'var(--bg-surface)',
                borderColor: h.days?.[h.days.length - 1]
                  ? 'color-mix(in srgb, var(--ok) 35%, transparent)'
                  : 'var(--line)',
                color: h.days?.[h.days.length - 1] ? 'var(--ok-ink)' : 'var(--ink-2)',
              }"
              @click="emit('toggle-habit', { habitId: h.id, date: todayDate })"
            >
              <span>{{ h.days?.[h.days.length - 1] ? '✓' : '○' }}</span>
              <span>{{ h.name }}</span>
            </button>
          </div>
        </section>
      </div>

      <!-- 右侧辅栏：想法停车场 + 今日精力速记 -->
      <div class="section-stack" style="gap: 20px">
        <section class="card p-card" aria-label="想法停车场">
          <div class="flex-between" style="margin-bottom: 14px">
            <div>
              <h3 style="margin: 0; font-size: 15.5px; font-weight: 600">想法停车场</h3>
              <p class="muted" style="margin: 2px 0 0; font-size: 12.5px">临时杂念先存这里，不打断主线</p>
            </div>
            <button
              type="button"
              class="btn btn-ghost btn-sm"
              style="color: var(--brand-ink)"
              @click="emit('navigate', 'mind')"
            >
              全部 ({{ parkedThoughts.length }}) →
            </button>
          </div>

          <!-- 1秒速记框 -->
          <div style="padding-bottom: 14px; margin-bottom: 14px; border-bottom: 1px solid var(--line)">
            <textarea
              id="thought-capture-input"
              v-model="thoughtText"
              rows="2"
              class="field field-filled"
              placeholder="输入脑中的灵感、待办或情绪（⌘/Ctrl + Enter 存入）..."
              maxlength="1000"
              @keydown="handleThoughtKeydown"
            ></textarea>
            <div class="flex-between" style="margin-top: 10px">
              <div class="flex-row" style="gap: 4px">
                <button
                  v-for="c in categories"
                  :key="c.value"
                  type="button"
                  class="chip"
                  :class="{ active: thoughtCategory === c.value }"
                  @click="thoughtCategory = c.value"
                >
                  {{ c.label }}
                </button>
              </div>
              <button
                id="park-thought-btn"
                type="button"
                class="btn btn-primary btn-sm"
                :disabled="!thoughtText.trim()"
                @click="handleCreateThought"
              >
                存入
              </button>
            </div>
          </div>

          <!-- 停车场预览列表 -->
          <div v-if="parkedThoughts.length === 0" class="empty-box">停车场已清空，专注当前主线吧。</div>
          <div v-else style="display: flex; flex-direction: column; gap: 10px; max-height: 380px; overflow-y: auto">
            <article v-for="th in parkedThoughts" :key="th.id" class="panel-soft" style="padding: 13px 14px">
              <div class="flex-between" style="margin-bottom: 6px">
                <span class="tag" :class="`tag-${th.category}`">{{ catLabel(th.category) }}</span>
                <span class="muted" style="font-size: 12px">{{ formatTime(th.createdAt) }}</span>
              </div>
              <p style="margin: 0 0 10px; font-size: 13.5px; line-height: 1.55; white-space: pre-wrap">
                {{ th.content }}
              </p>
              <div class="flex-row" style="justify-content: flex-end; gap: 6px">
                <button type="button" class="btn btn-default btn-sm" @click="emit('promote-thought', th.id)">
                  转今日任务
                </button>
                <button type="button" class="btn btn-default btn-sm" @click="emit('convert-thought-note', th.id)">
                  转知识卡
                </button>
                <button
                  type="button"
                  class="btn btn-ghost btn-sm"
                  @click="emit('update-thought-status', { id: th.id, status: 'DROPPED' })"
                >
                  放下
                </button>
              </div>
            </article>
          </div>
        </section>

        <!-- 今日精力快速打点 -->
        <section class="card p-card" aria-label="今日精力状态">
          <div class="flex-between" style="margin-bottom: 12px">
            <div>
              <h3 style="margin: 0; font-size: 14.5px; font-weight: 600">今日精力状态</h3>
              <p class="muted" style="margin: 2px 0 0; font-size: 12px">
                当前评分：{{ currentEnergy }} / 5（{{ energyLabels[currentEnergy] }}）
              </p>
            </div>
            <button type="button" class="btn btn-default btn-sm" @click="emit('navigate', 'review')">写复盘</button>
          </div>
          <div class="energy-grid-5">
            <button
              v-for="lv in 5"
              :key="lv"
              type="button"
              :style="{
                padding: '8px 4px',
                borderRadius: '8px',
                border: '1px solid ' + (currentEnergy === lv ? 'var(--brand)' : 'var(--line)'),
                background: currentEnergy === lv ? 'var(--brand-soft)' : 'var(--bg-canvas)',
                color: currentEnergy === lv ? 'var(--brand-ink)' : 'var(--ink-2)',
                fontSize: '12px',
              }"
              @click="emit('quick-energy', lv)"
            >
              <div class="tnum" style="font-weight: 600">{{ lv }}</div>
              <div>{{ energyLabels[lv] }}</div>
            </button>
          </div>
        </section>
      </div>
    </div>
  </div>
</template>
