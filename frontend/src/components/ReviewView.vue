<script setup>
import { computed, ref, watch } from 'vue'

const props = defineProps({
  todayReview: { type: Object, default: null },
  recentReviews: { type: Array, required: true },
  trendPoints: { type: Array, required: true },
  todayTasks: { type: Array, required: true },
})

const emit = defineEmits(['save-review'])

const energyOptions = [
  { level: 1, label: '1 · 很疲惫' },
  { level: 2, label: '2 · 有点乱' },
  { level: 3, label: '3 · 平稳' },
  { level: 4, label: '4 · 较专注' },
  { level: 5, label: '5 · 状态极佳' },
]

const energyLevel = ref(3)
const progressNote = ref('')
const distractionNote = ref('')
const filterEnergy = ref(0)
const saving = ref(false)

watch(
  () => props.todayReview,
  (val) => {
    if (val) {
      energyLevel.value = val.energyLevel ?? 3
      progressNote.value = val.progressNote ?? ''
      distractionNote.value = val.distractionNote ?? ''
    }
  },
  { immediate: true }
)

const doneTodayTasks = computed(() => props.todayTasks.filter((t) => t.status === 'DONE'))

const filteredReviews = computed(() =>
  props.recentReviews.filter((r) => filterEnergy.value === 0 || r.energyLevel === filterEnergy.value)
)

const avgEnergy = computed(() => {
  const scored = props.trendPoints.filter((p) => p.energyLevel != null)
  if (!scored.length) return '-'
  const sum = scored.reduce((acc, p) => acc + p.energyLevel, 0)
  return (sum / scored.length).toFixed(1)
})

const totalDone14 = computed(() => props.trendPoints.reduce((acc, p) => acc + (p.doneTasks || 0), 0))

// SVG Trend Geometry
const svgW = 760
const svgH = 190
const padL = 32
const padR = 18
const padT = 18
const padB = 32
const plotW = svgW - padL - padR
const plotH = svgH - padT - padB

function xAt(idx) {
  const count = props.trendPoints.length
  if (count <= 1) return padL
  return padL + (idx * plotW) / (count - 1)
}

function yForEnergy(lv) {
  return padT + plotH - ((lv - 1) / 4) * plotH
}

function barHeight(doneTasks) {
  return (Math.min(doneTasks || 0, 4) / 4) * (plotH * 0.62)
}

function shortDate(iso) {
  if (!iso) return ''
  return String(iso).slice(5)
}

const energyLinePoints = computed(() => {
  return props.trendPoints
    .map((p, i) => (p.energyLevel != null ? `${xAt(i).toFixed(1)},${yForEnergy(p.energyLevel).toFixed(1)}` : null))
    .filter(Boolean)
    .join(' ')
})

const energyAreaPoints = computed(() => {
  const valid = props.trendPoints
    .map((p, i) => (p.energyLevel != null ? { x: xAt(i), y: yForEnergy(p.energyLevel) } : null))
    .filter(Boolean)
  if (valid.length < 2) return ''
  const first = valid[0]
  const last = valid[valid.length - 1]
  const mid = valid.map((pt) => `${pt.x.toFixed(1)},${pt.y.toFixed(1)}`).join(' ')
  return `${first.x.toFixed(1)},${padT + plotH} ${mid} ${last.x.toFixed(1)},${padT + plotH}`
})

async function handleSave() {
  saving.value = true
  try {
    await emit('save-review', {
      energyLevel: energyLevel.value,
      progressNote: progressNote.value,
      distractionNote: distractionNote.value,
    })
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="section-stack">
    <!-- 14 天精力与主线推进趋势 SVG 图表 -->
    <section class="card p-card" aria-label="14 天精力与主线推进趋势">
      <div class="flex-between" style="margin-bottom: 14px">
        <div>
          <h3 style="margin: 0; font-size: 15.5px; font-weight: 600">14 天精力与主线推进趋势</h3>
          <p class="muted" style="margin: 2px 0 0; font-size: 12.5px">
            浅灰柱为每日完成任务数，主色折线为精力评分（1~5）
          </p>
        </div>
        <div class="flex-row tnum secondary" style="gap: 16px; font-size: 12.5px">
          <span>
            平均精力 <strong style="color: var(--brand-ink)">{{ avgEnergy }}</strong>
          </span>
          <span>
            14天累计推进 <strong style="color: var(--ink-1)">{{ totalDone14 }} 件</strong>
          </span>
        </div>
      </div>

      <div style="width: 100%; overflow-x: auto">
        <svg
          :viewBox="`0 0 ${svgW} ${svgH}`"
          style="width: 100%; min-width: 580px; height: auto; display: block"
          role="img"
          aria-label="14天精力与推进趋势图"
        >
          <template v-for="lv in [1, 3, 5]" :key="`grid-${lv}`">
            <line
              :x1="padL"
              :y1="yForEnergy(lv)"
              :x2="svgW - padR"
              :y2="yForEnergy(lv)"
              stroke="var(--line)"
              stroke-dasharray="3 4"
            />
            <text :x="padL - 8" :y="yForEnergy(lv) + 4" text-anchor="end" font-size="12" fill="var(--ink-3)">
              {{ lv }}
            </text>
          </template>

          <rect
            v-for="(p, i) in trendPoints"
            :key="`bar-${p.date}`"
            :x="(xAt(i) - 8).toFixed(1)"
            :y="(padT + plotH - barHeight(p.doneTasks)).toFixed(1)"
            width="16"
            :height="barHeight(p.doneTasks).toFixed(1)"
            rx="4"
            fill="var(--bg-hover)"
          >
            <title>
              {{ shortDate(p.date) }} · 完成 {{ p.doneTasks }} 件 · 精力 {{ p.energyLevel ?? '未打点' }}
            </title>
          </rect>

          <polygon v-if="energyAreaPoints" :points="energyAreaPoints" fill="var(--brand-soft)" opacity="0.7" />
          <polyline
            v-if="energyLinePoints"
            :points="energyLinePoints"
            fill="none"
            stroke="var(--brand)"
            stroke-width="2.2"
            stroke-linecap="round"
            stroke-linejoin="round"
          />

          <template v-for="(p, i) in trendPoints" :key="`pt-${p.date}`">
            <circle
              v-if="p.energyLevel != null"
              :cx="xAt(i).toFixed(1)"
              :cy="yForEnergy(p.energyLevel).toFixed(1)"
              r="3.8"
              fill="var(--bg-surface)"
              stroke="var(--brand)"
              stroke-width="2"
            >
              <title>{{ shortDate(p.date) }} · 精力 {{ p.energyLevel }}/5 · 完成 {{ p.doneTasks }} 件</title>
            </circle>
            <text
              v-if="i % 2 === 0 || i === trendPoints.length - 1"
              :x="xAt(i).toFixed(1)"
              :y="svgH - 8"
              text-anchor="middle"
              font-size="12"
              fill="var(--ink-3)"
            >
              {{ shortDate(p.date) }}
            </text>
          </template>
        </svg>
      </div>
    </section>

    <!-- 今日极简复盘表单 -->
    <section class="card p-card" style="display: flex; flex-direction: column; gap: 16px" aria-label="今日极简复盘">
      <div class="flex-between">
        <div>
          <h3 style="margin: 0; font-size: 15.5px; font-weight: 600">今日极简复盘</h3>
          <p class="muted" style="margin: 2px 0 0; font-size: 12.5px">看见真实推进，温和记录岔路</p>
        </div>
        <button id="save-review-btn" type="button" class="btn btn-primary btn-sm" :disabled="saving" @click="handleSave">
          {{ saving ? '保存中...' : '保存今日复盘' }}
        </button>
      </div>

      <div v-if="doneTodayTasks.length" class="panel-soft flex-row" style="padding: 10px 12px; font-size: 12.5px">
        <span style="font-weight: 500; color: var(--brand-ink)">今日已完成参考：</span>
        <span
          v-for="t in doneTodayTasks"
          :key="t.id"
          style="padding: 2px 8px; border-radius: 6px; background: var(--bg-surface); border: 1px solid var(--line)"
        >
          {{ t.title }}
        </span>
      </div>

      <div class="flex-row">
        <button
          v-for="opt in energyOptions"
          :key="opt.level"
          type="button"
          :style="{
            padding: '8px 14px',
            borderRadius: '8px',
            border: '1px solid ' + (energyLevel === opt.level ? 'var(--brand)' : 'var(--line)'),
            background: energyLevel === opt.level ? 'var(--brand-soft)' : 'var(--bg-canvas)',
            color: energyLevel === opt.level ? 'var(--brand-ink)' : 'var(--ink-2)',
            fontWeight: energyLevel === opt.level ? 600 : 400,
            fontSize: '13px',
          }"
          @click="energyLevel = opt.level"
        >
          {{ opt.label }}
        </button>
      </div>

      <div class="grid-2">
        <div>
          <label for="review-progress" class="field-label">今天推进了什么</label>
          <textarea
            id="review-progress"
            v-model="progressNote"
            rows="4"
            maxlength="1000"
            class="field field-filled"
            placeholder="哪怕推进了 10 分钟也值得记录..."
          ></textarea>
        </div>
        <div>
          <label for="review-distraction" class="field-label">今天被什么岔路拉走了</label>
          <textarea
            id="review-distraction"
            v-model="distractionNote"
            rows="4"
            maxlength="1000"
            class="field field-filled"
            placeholder="看见触发模式，下次更快拉回主线..."
          ></textarea>
        </div>
      </div>
    </section>

    <!-- 历史足迹时间轴 -->
    <section class="card p-card" style="display: flex; flex-direction: column; gap: 14px" aria-label="近期复盘足迹">
      <div class="flex-between">
        <h3 style="margin: 0; font-size: 15.5px; font-weight: 600">近期足迹</h3>
        <div class="flex-row" style="gap: 6px">
          <button type="button" class="chip" :class="{ active: filterEnergy === 0 }" @click="filterEnergy = 0">
            全部
          </button>
          <button
            v-for="lv in [5, 4, 3, 2, 1]"
            :key="lv"
            type="button"
            class="chip"
            :class="{ active: filterEnergy === lv }"
            @click="filterEnergy = lv"
          >
            精力 {{ lv }}
          </button>
        </div>
      </div>

      <div v-if="filteredReviews.length === 0" class="empty-box">暂无符合条件的复盘足迹。</div>
      <div v-else style="display: flex; flex-direction: column; gap: 10px">
        <article v-for="r in filteredReviews" :key="r.id" class="panel-soft" style="padding: 16px">
          <div class="flex-between" style="margin-bottom: 10px">
            <span class="tnum" style="font-weight: 600; font-size: 13.5px">{{ r.reviewDate }}</span>
            <span class="tag tag-WORK tnum">精力 {{ r.energyLevel }}/5</span>
          </div>
          <div class="grid-2" style="font-size: 13.5px">
            <div>
              <div style="font-size: 12px; font-weight: 500; color: var(--ok-ink); margin-bottom: 4px">推进记录</div>
              <p class="secondary" style="margin: 0; white-space: pre-wrap">{{ r.progressNote || '（未填写）' }}</p>
            </div>
            <div>
              <div style="font-size: 12px; font-weight: 500; color: var(--amber-ink); margin-bottom: 4px">岔路觉察</div>
              <p class="secondary" style="margin: 0; white-space: pre-wrap">{{ r.distractionNote || '（未填写）' }}</p>
            </div>
          </div>
        </article>
      </div>
    </section>
  </div>
</template>
