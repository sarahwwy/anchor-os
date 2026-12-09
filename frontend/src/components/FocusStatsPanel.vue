<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { NButton, NCard, NEmpty, NInput, NPopconfirm, NTab, NTabs, NTag, useMessage } from 'naive-ui'
import { api } from '../api/client'

const props = defineProps({
  tasks: { type: Array, default: () => [] },
})

const emit = defineEmits(['session-saved'])
const message = useMessage()

const mode = ref('focus') // 'focus' | 'break'
const focusMins = ref(25)
const breakMins = ref(5)
const secondsLeft = ref(25 * 60)
const running = ref(false)
const taskLabel = ref('')
const category = ref('工作')
const selectedTaskId = ref(null)
let tickHandle = null

const categories = ['工作', '学习', '生活', '运动', '创作']
const catColors = {
  工作: '#2b7ff7',
  学习: '#f59e0b',
  生活: '#0ea96e',
  运动: '#ef4444',
  创作: '#8b5cf6',
}

const statsRange = ref('week')
const stats = ref({
  totalMinutes: 0,
  completedCount: 0,
  totalCount: 0,
  completionRate: 0,
  dailyStats: [],
  categoryStats: [],
  labelStats: [],
  sessions: [],
})

const totalSeconds = computed(() => (mode.value === 'focus' ? focusMins.value : breakMins.value) * 60)
const ringR = 72
const ringC = 2 * Math.PI * ringR
const ringOffset = computed(() => {
  const ratio = totalSeconds.value ? (totalSeconds.value - secondsLeft.value) / totalSeconds.value : 0
  return ringC * (1 - Math.min(1, Math.max(0, ratio)))
})
const displayClock = computed(() => {
  const m = Math.floor(secondsLeft.value / 60)
  const s = secondsLeft.value % 60
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
})
const maxDailyMinutes = computed(() => {
  const mx = (stats.value.dailyStats || []).reduce((m, d) => Math.max(m, d.minutes || 0), 0)
  return mx > 0 ? mx : 25
})

function adjustFocus(delta) {
  if (running.value) return
  focusMins.value = Math.min(120, Math.max(5, focusMins.value + delta))
  if (mode.value === 'focus') secondsLeft.value = focusMins.value * 60
}

function adjustBreak(delta) {
  if (running.value) return
  breakMins.value = Math.min(30, Math.max(1, breakMins.value + delta))
  if (mode.value === 'break') secondsLeft.value = breakMins.value * 60
}

function pickTask(task) {
  selectedTaskId.value = task.id
  taskLabel.value = task.title
}

function stopTick() {
  if (tickHandle) {
    clearInterval(tickHandle)
    tickHandle = null
  }
  running.value = false
}

function toggleTimer() {
  if (running.value) {
    stopTick()
    return
  }
  running.value = true
  tickHandle = setInterval(() => {
    if (secondsLeft.value > 1) {
      secondsLeft.value -= 1
    } else {
      stopTick()
      secondsLeft.value = 0
      if (mode.value === 'focus') {
        finishAndSave(true)
      } else {
        message.info('休息结束，可以开启下一轮专注')
        mode.value = 'focus'
        secondsLeft.value = focusMins.value * 60
      }
    }
  }, 1000)
}

function resetTimer() {
  stopTick()
  mode.value = 'focus'
  secondsLeft.value = focusMins.value * 60
}

async function finishAndSave(autoComplete = false) {
  stopTick()
  const elapsedSecs = Math.max(60, totalSeconds.value - secondsLeft.value)
  const actualMinutes = autoComplete ? focusMins.value : Math.max(1, Math.round(elapsedSecs / 60))
  try {
    await api.createFocusSession({
      taskId: selectedTaskId.value,
      taskLabel: taskLabel.value.trim() || '自由专注',
      category: category.value,
      plannedMinutes: focusMins.value,
      actualMinutes,
      completed: true,
    })
    message.success(`已记录本次专注 ${actualMinutes} 分钟 ✓`)
    emit('session-saved')
    await loadStats()
    // 切换至休息倒计时准备
    mode.value = 'break'
    secondsLeft.value = breakMins.value * 60
  } catch (err) {
    message.error(err.message || '保存专注记录失败')
  }
}

async function deleteSession(id) {
  try {
    await api.deleteFocusSession(id)
    message.success('已删除该条专注记录')
    await loadStats()
  } catch (err) {
    message.error(err.message)
  }
}

async function loadStats() {
  try {
    stats.value = await api.listFocusSessions(statsRange.value)
  } catch {}
}

function changeRange(val) {
  statsRange.value = val
  loadStats()
}

onMounted(loadStats)
onBeforeUnmount(stopTick)
</script>

<template>
  <div class="focus-panel-grid">
    <!-- 左：自定义番茄闹钟 -->
    <NCard :bordered="true" content-style="padding: 20px; display: flex; flex-direction: column; align-items: center; gap: 14px;">
      <div class="flex-between" style="width: 100%">
        <strong style="font-size: 15px">🍅 番茄专注钟</strong>
        <NTag size="small" :type="mode === 'focus' ? 'success' : 'info'" :bordered="false">
          {{ mode === 'focus' ? '专注模式' : '休息模式' }}
        </NTag>
      </div>

      <!-- 大圆环倒计时 -->
      <div class="clock-ring-wrap">
        <svg width="172" height="172" viewBox="0 0 172 172">
          <circle cx="86" cy="86" :r="ringR" fill="none" stroke="var(--bg-subtle)" stroke-width="10" />
          <circle
            cx="86"
            cy="86"
            :r="ringR"
            fill="none"
            :stroke="mode === 'focus' ? 'var(--brand)' : '#2b7ff7'"
            stroke-width="10"
            stroke-linecap="round"
            :stroke-dasharray="ringC"
            :stroke-dashoffset="ringOffset"
            transform="rotate(-90 86 86)"
          />
        </svg>
        <div class="clock-center">
          <div class="clock-num tnum">{{ displayClock }}</div>
          <div class="clock-sub">{{ running ? '专注进行中' : mode === 'focus' ? '准备开始' : '短暂休息' }}</div>
        </div>
      </div>

      <!-- 自定义专注/休息时长 -->
      <div class="dur-pair">
        <div class="dur-box">
          <div class="dur-lbl">专注 (分钟)</div>
          <div class="dur-ops">
            <NButton size="tiny" circle secondary :disabled="running" @click="adjustFocus(-5)">-</NButton>
            <strong class="tnum" style="font-size: 16px; min-width: 28px; text-align: center">{{ focusMins }}</strong>
            <NButton size="tiny" circle secondary :disabled="running" @click="adjustFocus(5)">+</NButton>
          </div>
        </div>
        <div class="dur-box">
          <div class="dur-lbl">休息 (分钟)</div>
          <div class="dur-ops">
            <NButton size="tiny" circle secondary :disabled="running" @click="adjustBreak(-1)">-</NButton>
            <strong class="tnum" style="font-size: 16px; min-width: 28px; text-align: center">{{ breakMins }}</strong>
            <NButton size="tiny" circle secondary :disabled="running" @click="adjustBreak(1)">+</NButton>
          </div>
        </div>
      </div>

      <!-- 分类与任务标签 -->
      <div style="width: 100%; display: flex; flex-direction: column; gap: 8px">
        <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
          <button
            v-for="c in categories"
            :key="c"
            type="button"
            class="cat-chip"
            :class="{ active: category === c }"
            @click="category = c"
          >
            <span class="cat-dot" :style="{ background: catColors[c] }"></span>
            {{ c }}
          </button>
        </div>
        <NInput
          v-model:value="taskLabel"
          size="small"
          maxlength="120"
          placeholder="任务标签（如：写代码、刷题、阅读复盘）"
        />
        <div v-if="tasks.length" class="flex-row" style="gap: 4px; flex-wrap: wrap">
          <span class="muted" style="font-size: 11.5px">关联今日待办：</span>
          <NTag
            v-for="t in tasks.filter((x) => x.status !== 'DONE').slice(0, 3)"
            :key="t.id"
            size="tiny"
            round
            style="cursor: pointer"
            :type="selectedTaskId === t.id ? 'success' : 'default'"
            @click="pickTask(t)"
          >
            {{ t.title.slice(0, 14) }}
          </NTag>
        </div>
      </div>

      <!-- 操作按钮 -->
      <div class="flex-row" style="width: 100%; gap: 8px">
        <NButton type="primary" style="flex: 1" @click="toggleTimer">
          {{ running ? '暂停专注' : '开始专注' }}
        </NButton>
        <NButton v-if="mode === 'focus'" secondary type="primary" @click="finishAndSave(false)">
          完成记录
        </NButton>
        <NButton quaternary @click="resetTimer">重置</NButton>
      </div>
    </NCard>

    <!-- 右：时间统计看板（对标小程序时间统计页） -->
    <NCard :bordered="true" content-style="padding: 20px; display: flex; flex-direction: column; gap: 14px;">
      <div class="flex-between" style="flex-wrap: wrap; gap: 8px">
        <strong style="font-size: 15px">📊 专注时间统计</strong>
        <NTabs :value="statsRange" type="segment" size="small" style="width: 196px" @update:value="changeRange">
          <NTab name="week">本周</NTab>
          <NTab name="month">本月</NTab>
          <NTab name="all">全部</NTab>
        </NTabs>
      </div>

      <div class="stat-kpis">
        <div class="kpi-tile green">
          <div class="kpi-lbl">专注总时长</div>
          <div class="kpi-val tnum">{{ stats.totalMinutes }} 分钟</div>
          <div class="kpi-sub tnum">约 {{ (stats.totalMinutes / 60).toFixed(1) }} 小时</div>
        </div>
        <div class="kpi-tile blue">
          <div class="kpi-lbl">完成次数</div>
          <div class="kpi-val tnum">{{ stats.completedCount }}</div>
          <div class="kpi-sub tnum">完成率 {{ stats.completionRate }}%</div>
        </div>
      </div>

      <!-- 每日专注时长柱状图 -->
      <div v-if="stats.dailyStats && stats.dailyStats.length">
        <div class="sub-head">每日专注时长</div>
        <div class="daily-bars">
          <div v-for="d in stats.dailyStats.slice(-10)" :key="d.date" class="bar-col">
            <div class="bar-track">
              <div
                class="bar-fill"
                :style="{ height: `${Math.max(4, Math.round((d.minutes / maxDailyMinutes) * 100))}%` }"
                :title="`${d.date}: ${d.minutes} 分钟 (${d.count} 次)`"
              />
            </div>
            <span class="bar-lbl tnum">{{ String(d.date).slice(5) }}</span>
          </div>
        </div>
      </div>

      <!-- 任务分类 / 标签时间分布 -->
      <div v-if="stats.labelStats && stats.labelStats.length">
        <div class="sub-head">任务标签时间分布</div>
        <div style="display: flex; flex-direction: column; gap: 8px">
          <div v-for="l in stats.labelStats.slice(0, 5)" :key="l.label" class="dist-row">
            <div class="flex-between" style="font-size: 12.5px; margin-bottom: 3px">
              <span style="font-weight: 500">{{ l.label }}</span>
              <span class="muted tnum">{{ l.percent }}% · {{ l.minutes }} 分钟</span>
            </div>
            <div class="dist-track">
              <div class="dist-fill" :style="{ width: `${l.percent}%` }" />
            </div>
          </div>
        </div>
      </div>
      <NEmpty v-else description="暂无专注记录，完成一次番茄专注即可生成统计" style="padding: 18px 0" />

      <!-- 最近记录 -->
      <div v-if="stats.sessions && stats.sessions.length" style="border-top: 1px solid var(--line); padding-top: 10px">
        <div class="sub-head">最近专注记录</div>
        <div style="display: flex; flex-direction: column; gap: 6px; max-height: 150px; overflow-y: auto">
          <div v-for="s in stats.sessions.slice(0, 8)" :key="s.id" class="sess-row">
            <div class="flex-row" style="gap: 6px; min-width: 0">
              <NTag size="tiny" :bordered="false">{{ s.category }}</NTag>
              <span style="font-size: 12.5px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap">
                {{ s.taskLabel }}
              </span>
            </div>
            <div class="flex-row" style="gap: 8px; flex-shrink: 0">
              <span class="muted tnum" style="font-size: 12px">{{ s.actualMinutes }}m · {{ String(s.sessionDate).slice(5) }}</span>
              <NPopconfirm @positive-click="deleteSession(s.id)">
                <template #trigger>
                  <NButton text size="tiny" type="error">删除</NButton>
                </template>
                确认删除这条专注记录吗？
              </NPopconfirm>
            </div>
          </div>
        </div>
      </div>
    </NCard>
  </div>
</template>

<style scoped>
.focus-panel-grid {
  display: grid;
  grid-template-columns: minmax(290px, 360px) minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}
@media (max-width: 900px) {
  .focus-panel-grid {
    grid-template-columns: 1fr;
  }
}
.clock-ring-wrap {
  position: relative;
  width: 172px;
  height: 172px;
  display: flex;
  align-items: center;
  justify-content: center;
}
.clock-center {
  position: absolute;
  text-align: center;
}
.clock-num {
  font-size: 34px;
  font-weight: 800;
  letter-spacing: -0.02em;
}
.clock-sub {
  font-size: 12px;
  color: var(--ink-3);
  margin-top: 2px;
}
.dur-pair {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
  width: 100%;
}
.dur-box {
  background: var(--bg-soft);
  border: 1px solid var(--line);
  border-radius: 12px;
  padding: 10px;
  text-align: center;
}
.dur-lbl {
  font-size: 11.5px;
  color: var(--ink-3);
  margin-bottom: 6px;
}
.dur-ops {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
}
.cat-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 4px 10px;
  border-radius: 999px;
  border: 1px solid var(--line);
  background: var(--bg-soft);
  color: var(--ink-2);
  font-size: 12px;
  cursor: pointer;
}
.cat-chip.active {
  border-color: var(--brand);
  background: var(--brand-soft);
  color: var(--brand-ink);
  font-weight: 600;
}
.cat-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
}
.stat-kpis {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}
.kpi-tile {
  padding: 12px 14px;
  border-radius: 14px;
}
.kpi-tile.green {
  background: rgba(14, 169, 110, 0.1);
}
.kpi-tile.blue {
  background: rgba(43, 127, 247, 0.1);
}
.kpi-lbl {
  font-size: 12px;
  color: var(--ink-3);
}
.kpi-val {
  font-size: 22px;
  font-weight: 700;
  margin-top: 2px;
}
.kpi-sub {
  font-size: 11.5px;
  color: var(--ink-3);
  margin-top: 2px;
}
.sub-head {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ink-2);
  margin-bottom: 8px;
}
.daily-bars {
  display: flex;
  align-items: flex-end;
  gap: 8px;
  height: 92px;
}
.bar-col {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  height: 100%;
}
.bar-track {
  flex: 1;
  width: 100%;
  max-width: 24px;
  display: flex;
  align-items: flex-end;
  background: var(--bg-soft);
  border-radius: 6px;
  overflow: hidden;
}
.bar-fill {
  width: 100%;
  background: linear-gradient(180deg, #10b981, #059669);
  border-radius: 6px 6px 0 0;
}
.bar-lbl {
  font-size: 10.5px;
  color: var(--ink-3);
}
.dist-track {
  height: 6px;
  background: var(--bg-subtle);
  border-radius: 999px;
  overflow: hidden;
}
.dist-fill {
  height: 100%;
  background: var(--brand);
  border-radius: 999px;
}
.sess-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  padding: 5px 8px;
  border-radius: 8px;
  background: var(--bg-soft);
}
</style>
