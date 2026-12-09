<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import {
  NButton,
  NDrawer,
  NDrawerContent,
  NEmpty,
  NInput,
  NModal,
  NSpin,
  NTab,
  NTabs,
  NTag,
  useMessage,
} from 'naive-ui'
import { api } from '../api/client'
import { calendarApi } from '../api/calendar'

const emit = defineEmits(['navigate'])
const message = useMessage()

const TYPE_META = [
  { key: 'REMINDER', label: '提醒', color: '#2f6fe4' },
  { key: 'FOLLOW_UP', label: '复诊', color: '#d9363e' },
  { key: 'DOC_EXPIRY', label: '证件到期', color: '#e8830c' },
  { key: 'SUBSCRIPTION', label: '订阅续费', color: '#8a4fd6' },
  { key: 'BIRTHDAY', label: '生日', color: '#e0578f' },
  { key: 'CONTACT_DUE', label: '该联系', color: '#7b8794' },
  { key: 'TRAVEL', label: '旅行', color: '#12a3a8' },
  { key: 'MED_RUNOUT', label: '药将用完', color: '#2e9d57' },
  { key: 'REVIEW', label: '已复盘', color: '#9aa5b1' },
]
const META_MAP = Object.fromEntries(TYPE_META.map((t) => [t.key, t]))
const TYPES_KEY = 'anchoros.calendar.types'
const WEEK_LABELS = ['一', '二', '三', '四', '五', '六', '日']

function fmt(d) {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}
function parse(s) {
  const [y, m, d] = s.split('-').map(Number)
  return new Date(y, m - 1, d)
}
function addDays(d, n) {
  const x = new Date(d)
  x.setDate(x.getDate() + n)
  return x
}
function mondayOf(d) {
  const x = new Date(d)
  const dow = (x.getDay() + 6) % 7
  x.setDate(x.getDate() - dow)
  return x
}

const todayStr = fmt(new Date())
const view = ref('month') // month | week | agenda
const cursor = ref(new Date())
const events = ref([])
const loading = ref(false)
const selectedDay = ref(null)
const showDrawer = ref(false)

const selectedTypes = ref(TYPE_META.map((t) => t.key))
try {
  const saved = JSON.parse(localStorage.getItem(TYPES_KEY) || 'null')
  if (Array.isArray(saved)) selectedTypes.value = saved.filter((k) => META_MAP[k])
} catch {
  /* ignore */
}

const range = computed(() => {
  const c = cursor.value
  if (view.value === 'week') {
    const start = mondayOf(c)
    return { from: start, to: addDays(start, 6) }
  }
  const first = new Date(c.getFullYear(), c.getMonth(), 1)
  const last = new Date(c.getFullYear(), c.getMonth() + 1, 0)
  if (view.value === 'agenda') return { from: first, to: last }
  const start = mondayOf(first)
  return { from: start, to: addDays(start, 41) }
})

const title = computed(() => {
  const c = cursor.value
  if (view.value === 'week') {
    return `${fmt(range.value.from)} ~ ${fmt(range.value.to)}`
  }
  return `${c.getFullYear()} 年 ${c.getMonth() + 1} 月`
})

async function load() {
  if (!selectedTypes.value.length) {
    events.value = []
    return
  }
  loading.value = true
  try {
    const all = selectedTypes.value.length === TYPE_META.length
    events.value = await calendarApi.events(
      fmt(range.value.from),
      fmt(range.value.to),
      all ? [] : selectedTypes.value
    )
  } catch (err) {
    message.error(err.message)
  } finally {
    loading.value = false
  }
}

watch([view, cursor], load)
onMounted(load)

function toggleType(key) {
  const i = selectedTypes.value.indexOf(key)
  if (i >= 0) selectedTypes.value.splice(i, 1)
  else selectedTypes.value.push(key)
  localStorage.setItem(TYPES_KEY, JSON.stringify(selectedTypes.value))
  load()
}

function shift(dir) {
  const c = cursor.value
  if (view.value === 'week') cursor.value = addDays(c, dir * 7)
  else cursor.value = new Date(c.getFullYear(), c.getMonth() + dir, 1)
}
function goToday() {
  cursor.value = new Date()
}

// 事件按"覆盖的日期"归档（跨天旅行在区间内每天都显示）
const eventsByDay = computed(() => {
  const map = {}
  for (const e of events.value) {
    const start = parse(e.date)
    const end = e.endDate ? parse(e.endDate) : start
    for (let d = start; d <= end; d = addDays(d, 1)) {
      const key = fmt(d)
      if (key < fmt(range.value.from) || key > fmt(range.value.to)) continue
      ;(map[key] ||= []).push(e)
    }
  }
  return map
})

const monthCells = computed(() => {
  const cells = []
  for (let i = 0; i < 42; i++) {
    const d = addDays(range.value.from, i)
    cells.push({
      key: fmt(d),
      day: d.getDate(),
      inMonth: d.getMonth() === cursor.value.getMonth(),
    })
  }
  return cells
})
const weekCells = computed(() =>
  Array.from({ length: 7 }, (_, i) => {
    const d = addDays(range.value.from, i)
    return { key: fmt(d), day: d.getDate(), label: `周${WEEK_LABELS[i]}`, inMonth: true }
  })
)
const agendaDays = computed(() =>
  Object.keys(eventsByDay.value)
    .sort()
    .map((k) => ({ key: k, items: eventsByDay.value[k] }))
)

function isOverdue(e) {
  return e.sourceType === 'REMINDER' && e.status === 'PENDING' && e.date < todayStr
}
function isDone(e) {
  return e.sourceType === 'REMINDER' && e.status === 'DONE'
}
function chipStyle(e) {
  const color = isOverdue(e) ? '#d9363e' : META_MAP[e.sourceType]?.color || '#888'
  return { background: color + '22', color, borderLeft: `3px solid ${color}` }
}

const dayEvents = computed(() => (selectedDay.value ? eventsByDay.value[selectedDay.value] || [] : []))

function openDay(key) {
  selectedDay.value = key
  showDrawer.value = true
}

function openEvent(e) {
  showDrawer.value = false
  emit('navigate', e.link)
}

// ---------- 快速新增提醒 ----------
const showAdd = ref(false)
const addForm = ref({ title: '', time: '' })
const saving = ref(false)

function openAdd() {
  addForm.value = { title: '', time: '' }
  showAdd.value = true
}

async function submitAdd() {
  const t = addForm.value.title.trim()
  if (!t || !selectedDay.value) return
  saving.value = true
  try {
    await api.createPersonalReminder({
      title: t,
      category: 'GENERAL',
      remindDate: selectedDay.value,
      remindTime: addForm.value.time.trim() || null,
      repeatRule: 'NONE',
      priority: 'NORMAL',
    })
    message.success('已添加提醒')
    showAdd.value = false
    await load()
  } catch (err) {
    message.error(err.message)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="calendar-view" style="display: flex; flex-direction: column; gap: 12px">
    <div class="flex-between" style="flex-wrap: wrap; gap: 8px">
      <div class="flex-row" style="gap: 8px">
        <NButton size="small" @click="shift(-1)">‹</NButton>
        <strong style="min-width: 150px; text-align: center">{{ title }}</strong>
        <NButton size="small" @click="shift(1)">›</NButton>
        <NButton size="small" secondary @click="goToday">今天</NButton>
      </div>
      <NTabs v-model:value="view" type="segment" size="small" style="width: 240px">
        <NTab name="month">月</NTab>
        <NTab name="week">周</NTab>
        <NTab name="agenda">议程</NTab>
      </NTabs>
    </div>

    <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
      <button
        v-for="t in TYPE_META"
        :key="t.key"
        type="button"
        class="cal-filter-pill"
        :class="{ active: selectedTypes.includes(t.key) }"
        :style="selectedTypes.includes(t.key) ? { borderColor: t.color + '66', background: t.color + '14' } : {}"
        @click="toggleType(t.key)"
      >
        <span class="cal-dot" :style="{ background: t.color }"></span>
        <span>{{ t.label }}</span>
      </button>
    </div>

    <NSpin :show="loading">
      <!-- 月 / 周视图 -->
      <div v-if="view !== 'agenda'">
        <div class="cal-grid cal-head">
          <div v-for="w in WEEK_LABELS" :key="w">{{ w }}</div>
        </div>
        <div class="cal-grid">
          <button
            v-for="c in view === 'month' ? monthCells : weekCells"
            :key="c.key"
            type="button"
            class="cal-cell"
            :class="{ dim: !c.inMonth, today: c.key === todayStr, tall: view === 'week' }"
            @click="openDay(c.key)"
          >
            <div class="cal-day">{{ c.day }}</div>
            <div
              v-for="e in (eventsByDay[c.key] || []).slice(0, view === 'week' ? 12 : 3)"
              :key="e.sourceType + e.sourceId + c.key"
              class="cal-chip"
              :class="{ done: isDone(e) }"
              :style="chipStyle(e)"
              :title="e.title"
            >
              {{ e.time ? e.time + ' ' : '' }}{{ e.title }}
            </div>
            <div v-if="view === 'month' && (eventsByDay[c.key] || []).length > 3" class="cal-more">
              +{{ eventsByDay[c.key].length - 3 }} 项
            </div>
          </button>
        </div>
      </div>

      <!-- 议程视图 -->
      <div v-else>
        <NEmpty v-if="!agendaDays.length && !loading" description="本月没有安排" />
        <div v-for="d in agendaDays" :key="d.key" style="margin-bottom: 10px">
          <div class="muted" style="font-size: 12px; margin-bottom: 4px">
            {{ d.key }}<span v-if="d.key === todayStr">（今天）</span>
          </div>
          <button
            v-for="e in d.items"
            :key="e.sourceType + e.sourceId + d.key"
            type="button"
            class="cal-chip agenda"
            :class="{ done: isDone(e) }"
            :style="chipStyle(e)"
            @click="openEvent(e)"
          >
            {{ e.time ? e.time + ' ' : '' }}{{ e.title }}
          </button>
        </div>
      </div>
    </NSpin>

    <NDrawer v-model:show="showDrawer" :width="360" placement="right">
      <NDrawerContent :title="selectedDay || ''" closable>
        <div class="flex-between" style="margin-bottom: 10px">
          <span class="muted" style="font-size: 12px">共 {{ dayEvents.length }} 项</span>
          <NButton size="small" type="primary" @click="openAdd">+ 快速添加提醒</NButton>
        </div>
        <NEmpty v-if="!dayEvents.length" description="这一天没有安排" />
        <button
          v-for="e in dayEvents"
          :key="e.sourceType + e.sourceId"
          type="button"
          class="cal-chip agenda"
          :class="{ done: isDone(e) }"
          :style="chipStyle(e)"
          @click="openEvent(e)"
        >
          <span style="font-size: 11px; opacity: 0.8">{{ META_MAP[e.sourceType]?.label }}</span><br />
          {{ e.time ? e.time + ' ' : '' }}{{ e.title }}
        </button>
      </NDrawerContent>
    </NDrawer>

    <NModal v-model:show="showAdd" preset="card" :title="`添加提醒 · ${selectedDay}`" style="width: min(420px, 94vw)">
      <div style="display: flex; flex-direction: column; gap: 10px">
        <NInput v-model:value="addForm.title" maxlength="160" placeholder="提醒内容" @keyup.enter="submitAdd" />
        <NInput v-model:value="addForm.time" maxlength="5" placeholder="时间（可选，如 09:30）" />
        <div style="display: flex; justify-content: flex-end">
          <NButton type="primary" :loading="saving" :disabled="!addForm.title.trim()" @click="submitAdd">
            保存
          </NButton>
        </div>
      </div>
    </NModal>
  </div>
</template>

<style scoped>
.cal-grid {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 4px;
}
.cal-head {
  text-align: center;
  font-size: 12px;
  opacity: 0.7;
  margin-bottom: 4px;
}
.cal-cell {
  min-height: 92px;
  padding: 4px;
  text-align: left;
  border: 1px solid var(--border-soft, rgba(128, 128, 128, 0.2));
  border-radius: 8px;
  background: transparent;
  color: inherit;
  cursor: pointer;
  overflow: hidden;
}
.cal-cell.tall {
  min-height: 220px;
}
.cal-cell.dim {
  opacity: 0.45;
}
.cal-cell.today {
  border-color: var(--accent, #2f6fe4);
  box-shadow: 0 0 0 1px var(--accent, #2f6fe4) inset;
}
.cal-day {
  font-size: 12px;
  margin-bottom: 2px;
}
.cal-chip {
  font-size: 11.5px;
  padding: 1px 5px;
  margin-bottom: 2px;
  border-radius: 4px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.cal-chip.agenda {
  display: block;
  width: 100%;
  text-align: left;
  padding: 6px 8px;
  margin-bottom: 6px;
  white-space: normal;
  font-size: 13px;
  border-top: 0;
  border-right: 0;
  border-bottom: 0;
  cursor: pointer;
}
.cal-chip.done {
  text-decoration: line-through;
  opacity: 0.6;
}
.cal-filter-pill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 4px 10px;
  border-radius: 999px;
  border: 1px solid var(--line);
  background: var(--bg-surface);
  color: var(--ink-3);
  font-size: 12px;
  cursor: pointer;
  transition: all 0.14s ease;
}
.cal-filter-pill.active {
  color: var(--ink-1);
  font-weight: 500;
}
.cal-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  flex-shrink: 0;
}
.cal-more {
  font-size: 11px;
  opacity: 0.7;
}
</style>
