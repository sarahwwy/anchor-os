<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import {
  NAlert,
  NButton,
  NCard,
  NEmpty,
  NInput,
  NInputNumber,
  NModal,
  NPopconfirm,
  NSelect,
  NTag,
  useMessage,
} from 'naive-ui'
import { healthExtraApi } from '../api/healthExtra'

const message = useMessage()

const definitions = ref([])
const records = ref([])
const selectedCodes = ref(['LDL_C', 'FBG'])
const range = ref('1y')
const trendSeries = ref([])

const compareDateA = ref('')
const compareDateB = ref('')
const compareResult = ref(null)

// 批量录入弹窗
const batchOpen = ref(false)
const batchDate = ref(new Date().toISOString().slice(0, 10))
const batchLabel = ref('')
const batchValues = ref({})
const parseTextInput = ref('')

// 自定义指标弹窗
const customOpen = ref(false)
const customForm = ref({ name: '', unit: '', category: '其他', defaultRefLow: null, defaultRefHigh: null })

const palette = ['#2080f0', '#18a058', '#f0a020']

const defOptions = computed(() =>
  definitions.value.filter((d) => d.active).map((d) => ({ label: `${d.name} (${d.unit || '-'})`, value: d.code }))
)

const groupedDefs = computed(() => {
  const map = new Map()
  for (const d of definitions.value.filter((x) => x.active)) {
    if (!map.has(d.category)) map.set(d.category, [])
    map.get(d.category).push(d)
  }
  return Array.from(map.entries()).map(([category, items]) => ({ category, items }))
})

const distinctDates = computed(() => {
  const set = new Set(records.value.map((r) => r.measureDate))
  return Array.from(set).sort().reverse().map((d) => ({ label: d, value: d }))
})

async function loadAll() {
  try {
    const [defs, list] = await Promise.all([
      healthExtraApi.listIndicatorDefinitions(),
      healthExtraApi.listIndicators(),
    ])
    definitions.value = defs || []
    records.value = list || []
    await loadTrend()
  } catch (err) {
    message.error(err.message)
  }
}

async function loadTrend() {
  if (!selectedCodes.value.length) {
    trendSeries.value = []
    return
  }
  try {
    trendSeries.value = await healthExtraApi.trendIndicators(selectedCodes.value.slice(0, 3), range.value)
  } catch (err) {
    message.error(err.message)
  }
}

onMounted(loadAll)
watch([selectedCodes, range], loadTrend)

function openBatch() {
  batchValues.value = {}
  parseTextInput.value = ''
  batchOpen.value = true
}

async function parseFromText() {
  if (!parseTextInput.value.trim()) return
  try {
    const cands = await healthExtraApi.parseIndicatorText(parseTextInput.value)
    if (!cands.length) {
      message.info('未识别到匹配的指标')
      return
    }
    for (const c of cands) {
      batchValues.value[c.code] = Number(c.value)
    }
    message.success(`已识别 ${cands.length} 项指标，请核对后保存`)
  } catch (err) {
    message.error(err.message)
  }
}

async function submitBatch() {
  const items = Object.entries(batchValues.value)
    .filter(([, val]) => val !== null && val !== undefined && val !== '')
    .map(([code, val]) => ({ code, value: Number(val) }))
  if (!items.length) {
    message.warning('请至少填写一项指标数值')
    return
  }
  try {
    await healthExtraApi.batchSaveIndicators({
      measureDate: batchDate.value,
      batchLabel: batchLabel.value || null,
      source: 'CHECKUP',
      items,
    })
    batchOpen.value = false
    message.success(`已保存 ${items.length} 项指标`)
    await loadAll()
  } catch (err) {
    message.error(err.message)
  }
}

async function runCompare() {
  if (!compareDateA.value || !compareDateB.value) {
    message.warning('请选择两个日期')
    return
  }
  try {
    compareResult.value = await healthExtraApi.compareIndicators(compareDateA.value, compareDateB.value)
  } catch (err) {
    message.error(err.message)
  }
}

async function removeIndicator(id) {
  try {
    await healthExtraApi.deleteIndicator(id)
    message.success('已删除')
    await loadAll()
  } catch (err) {
    message.error(err.message)
  }
}

async function submitCustomDef() {
  if (!customForm.value.name.trim()) return
  try {
    await healthExtraApi.createIndicatorDefinition(customForm.value)
    customOpen.value = false
    customForm.value = { name: '', unit: '', category: '其他', defaultRefLow: null, defaultRefHigh: null }
    message.success('已添加自定义指标')
    await loadAll()
  } catch (err) {
    message.error(err.message)
  }
}

function statusTagType(s) {
  if (s === 'HIGH' || s === 'LOW') return 'error'
  if (s === 'NORMAL') return 'success'
  return 'default'
}

function statusLabel(s) {
  if (s === 'HIGH') return '偏高'
  if (s === 'LOW') return '偏低'
  if (s === 'NORMAL') return '正常'
  return '-'
}

// SVG 趋势图坐标计算（单/多指标统一按各自 min-max 映射到 SVG 高度，或单指标展示参考带）
const primarySeries = computed(() => trendSeries.value[0] || null)
const chartBounds = computed(() => {
  const pts = primarySeries.value?.points || []
  let min = pts.reduce((m, p) => Math.min(m, Number(p.value)), Infinity)
  let max = pts.reduce((m, p) => Math.max(m, Number(p.value)), -Infinity)
  if (primarySeries.value?.refLow != null) min = Math.min(min, Number(primarySeries.value.refLow))
  if (primarySeries.value?.refHigh != null) max = Math.max(max, Number(primarySeries.value.refHigh))
  if (!Number.isFinite(min) || !Number.isFinite(max)) return { min: 0, max: 10 }
  if (min === max) return { min: min - 1, max: max + 1 }
  const pad = (max - min) * 0.15
  return { min: min - pad, max: max + pad }
})

function mapX(idx, total) {
  if (total <= 1) return 340
  return 50 + (idx / (total - 1)) * 600
}
function mapY(val) {
  const { min, max } = chartBounds.value
  return 165 - ((Number(val) - min) / (max - min)) * 135
}
</script>

<template>
  <div class="ind-wrap">
    <NAlert type="info" :show-icon="true">
      体检指标仅供个人记录参考，不能替代医生诊断。
    </NAlert>

    <div class="ind-toolbar">
      <div style="display: flex; gap: 8px; flex-wrap: wrap">
        <NButton type="primary" size="small" @click="openBatch">+ 批量录入指标</NButton>
        <NButton size="small" @click="customOpen = true">+ 自定义指标</NButton>
      </div>
      <NButton size="small" tag="a" :href="healthExtraApi.exportIndicatorsCsvUrl(selectedCodes, range)" target="_blank">
        导出 CSV
      </NButton>
    </div>

    <!-- 趋势图 -->
    <NCard title="指标趋势" size="small">
      <div class="trend-controls">
        <NSelect
          v-model:value="selectedCodes"
          multiple
          :max-tag-count="3"
          :options="defOptions"
          placeholder="选择 1~3 个指标"
          size="small"
          style="min-width: 260px; flex: 1"
        />
        <NSelect
          v-model:value="range"
          size="small"
          style="width: 120px"
          :options="[
            { label: '近 3 个月', value: '3m' },
            { label: '近 1 年', value: '1y' },
            { label: '全部', value: 'all' },
          ]"
        />
      </div>

      <div v-if="primarySeries && primarySeries.points?.length" style="margin-top: 10px">
        <div style="font-size: 12px; color: var(--text-secondary); margin-bottom: 4px">
          主视图：{{ primarySeries.name }} ({{ primarySeries.unit }})
          <span v-if="primarySeries.refLow != null || primarySeries.refHigh != null">
            · 参考范围 {{ primarySeries.refLow ?? '-' }} ~ {{ primarySeries.refHigh ?? '-' }}
          </span>
        </div>
        <svg viewBox="0 0 700 195" style="width: 100%; height: 195px">
          <rect
            v-if="primarySeries.refLow != null && primarySeries.refHigh != null"
            x="45"
            :y="mapY(primarySeries.refHigh)"
            width="610"
            :height="Math.max(2, mapY(primarySeries.refLow) - mapY(primarySeries.refHigh))"
            fill="rgba(24, 160, 88, 0.12)"
          />
          <polyline
            v-if="primarySeries.points.length > 1"
            fill="none"
            :stroke="palette[0]"
            stroke-width="2.2"
            :points="primarySeries.points.map((p, i) => `${mapX(i, primarySeries.points.length)},${mapY(p.value)}`).join(' ')"
          />
          <g v-for="(p, i) in primarySeries.points" :key="p.id">
            <circle
              :cx="mapX(i, primarySeries.points.length)"
              :cy="mapY(p.value)"
              r="5"
              :fill="p.abnormalStatus === 'HIGH' || p.abnormalStatus === 'LOW' ? '#d03050' : palette[0]"
            >
              <title>{{ p.date }}: {{ p.value }} {{ primarySeries.unit }} ({{ statusLabel(p.abnormalStatus) }})</title>
            </circle>
            <text
              :x="mapX(i, primarySeries.points.length)"
              y="185"
              font-size="10"
              text-anchor="middle"
              fill="currentColor"
              opacity="0.65"
            >
              {{ String(p.date).slice(5) }}
            </text>
          </g>
        </svg>
      </div>
      <NEmpty v-else description="暂无该指标测量记录" style="margin: 20px 0" />
    </NCard>

    <!-- 两次体检对比 -->
    <NCard title="两次指标对比" size="small">
      <div style="display: flex; gap: 8px; flex-wrap: wrap; align-items: center; margin-bottom: 10px">
        <NSelect v-model:value="compareDateA" :options="distinctDates" placeholder="基准日期" size="small" style="width: 160px" />
        <span>vs</span>
        <NSelect v-model:value="compareDateB" :options="distinctDates" placeholder="对比日期" size="small" style="width: 160px" />
        <NButton size="small" type="primary" @click="runCompare">对比</NButton>
      </div>
      <div v-if="compareResult?.rows?.length" class="cmp-table">
        <div class="cmp-row cmp-head">
          <span>指标</span><span>{{ compareResult.dateA }}</span><span>{{ compareResult.dateB }}</span><span>变化</span>
        </div>
        <div v-for="r in compareResult.rows" :key="r.code" class="cmp-row">
          <span>{{ r.name }} ({{ r.unit }})</span>
          <span>{{ r.valueA ?? '—' }}</span>
          <span>{{ r.valueB ?? '—' }}</span>
          <span>
            <template v-if="r.diff !== null">
              {{ Number(r.diff) > 0 ? '↑ +' : (Number(r.diff) < 0 ? '↓ ' : '') }}{{ r.diff }}
              <span v-if="r.diffPercent !== null">({{ r.diffPercent }}%)</span>
            </template>
            <template v-else>—</template>
          </span>
        </div>
      </div>
    </NCard>

    <!-- 历史记录列表 -->
    <NCard title="测量历史" size="small">
      <div v-if="records.length" class="rec-list">
        <div v-for="r in records" :key="r.id" class="rec-row">
          <div>
            <strong>{{ r.indicatorName }}</strong>
            <span class="muted"> · {{ r.measureDate }} · {{ r.category }}</span>
            <span v-if="r.batchLabel" class="muted"> · {{ r.batchLabel }}</span>
          </div>
          <div style="display: flex; align-items: center; gap: 8px">
            <strong>{{ r.value }} {{ r.unit }}</strong>
            <NTag size="tiny" :type="statusTagType(r.abnormalStatus)">{{ statusLabel(r.abnormalStatus) }}</NTag>
            <NPopconfirm @positive-click="removeIndicator(r.id)">
              <template #trigger>
                <NButton text size="tiny" type="error">删除</NButton>
              </template>
              确认删除该记录吗？
            </NPopconfirm>
          </div>
        </div>
      </div>
      <NEmpty v-else description="暂无指标记录" />
    </NCard>

    <!-- 批量录入弹窗 -->
    <NModal v-model:show="batchOpen" preset="card" title="批量录入体检指标" style="width: 680px; max-width: 95vw">
      <div style="display: flex; flex-direction: column; gap: 10px">
        <div style="display: flex; gap: 10px; flex-wrap: wrap">
          <NInput v-model:value="batchDate" type="date" size="small" style="width: 160px" />
          <NInput v-model:value="batchLabel" placeholder="批次名称（可选，如：2026 年度体检）" size="small" style="flex: 1" />
        </div>
        <div class="parse-box">
          <NInput
            v-model:value="parseTextInput"
            type="textarea"
            :rows="2"
            placeholder="可选：粘贴自由文本快速识别（如：LDL 3.8 mmol/L，空腹血糖 5.4）"
          />
          <NButton size="small" style="margin-top: 6px" @click="parseFromText">智能识别填入</NButton>
        </div>
        <div class="batch-cats">
          <div v-for="g in groupedDefs" :key="g.category" class="batch-cat">
            <div class="batch-cat-title">{{ g.category }}</div>
            <div class="batch-grid">
              <div v-for="d in g.items" :key="d.code" class="batch-item">
                <span class="batch-name">{{ d.name }} <small class="muted">({{ d.unit }})</small></span>
                <NInputNumber v-model:value="batchValues[d.code]" :precision="3" size="tiny" placeholder="-" style="width: 110px" />
              </div>
            </div>
          </div>
        </div>
      </div>
      <template #footer>
        <div style="display: flex; justify-content: flex-end; gap: 8px">
          <NButton @click="batchOpen = false">取消</NButton>
          <NButton type="primary" @click="submitBatch">保存录入</NButton>
        </div>
      </template>
    </NModal>

    <!-- 自定义指标弹窗 -->
    <NModal v-model:show="customOpen" preset="card" title="新增自定义指标" style="width: 400px; max-width: 92vw">
      <div style="display: flex; flex-direction: column; gap: 8px">
        <NInput v-model:value="customForm.name" placeholder="指标名称 *" />
        <NInput v-model:value="customForm.unit" placeholder="单位（如：mmol/L）" />
        <NInput v-model:value="customForm.category" placeholder="分类（如：其他）" />
        <div style="display: flex; gap: 8px">
          <NInputNumber v-model:value="customForm.defaultRefLow" placeholder="参考下限" style="flex: 1" />
          <NInputNumber v-model:value="customForm.defaultRefHigh" placeholder="参考上限" style="flex: 1" />
        </div>
      </div>
      <template #footer>
        <div style="display: flex; justify-content: flex-end; gap: 8px">
          <NButton @click="customOpen = false">取消</NButton>
          <NButton type="primary" @click="submitCustomDef">创建</NButton>
        </div>
      </template>
    </NModal>
  </div>
</template>

<style scoped>
.ind-wrap { display: flex; flex-direction: column; gap: 12px; }
.ind-toolbar { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px; }
.trend-controls { display: flex; gap: 8px; flex-wrap: wrap; align-items: center; }
.cmp-table { display: flex; flex-direction: column; border: 1px solid var(--border-color); border-radius: 8px; overflow: hidden; }
.cmp-row { display: grid; grid-template-columns: 1.5fr 1fr 1fr 1.2fr; padding: 8px 12px; font-size: 13px; border-bottom: 1px solid var(--border-color); }
.cmp-head { font-weight: 600; background: rgba(128, 128, 128, 0.06); }
.rec-list { display: flex; flex-direction: column; gap: 6px; max-height: 320px; overflow-y: auto; }
.rec-row { display: flex; justify-content: space-between; align-items: center; padding: 6px 0; border-bottom: 1px solid var(--border-color); font-size: 13px; }
.batch-cats { max-height: 340px; overflow-y: auto; display: flex; flex-direction: column; gap: 10px; }
.batch-cat-title { font-weight: 600; font-size: 13px; margin-bottom: 6px; }
.batch-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 6px; }
.batch-item { display: flex; justify-content: space-between; align-items: center; gap: 6px; font-size: 12px; }
.muted { opacity: 0.7; }
</style>
