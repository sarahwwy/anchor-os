<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import {
  NButton,
  NCard,
  NEmpty,
  NInput,
  NInputNumber,
  NModal,
  NProgress,
  NTag,
  useMessage,
} from 'naive-ui'
import { ledgerApi } from '../api/ledger'

const emit = defineEmits(['drill-category'])
const message = useMessage()

const now = new Date()
const selectedMonth = ref(`${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`)
const loading = ref(false)
const budgets = ref({ month: selectedMonth.value, totalBudget: {}, categories: [] })
const monthly = ref({
  month: selectedMonth.value,
  totalIncome: 0,
  totalExpense: 0,
  balance: 0,
  savingsRate: 0,
  expenseByCategory: [],
  topMerchants: [],
})
const trend = ref([])

const budgetModalOpen = ref(false)
const budgetFormTotal = ref(null)
const budgetFormItems = ref([])

const palette = ['#2080f0', '#18a058', '#f0a020', '#d03050', '#8a2be2', '#00a896', '#ff6b6b', '#5c7cfa']

function formatMoney(v) {
  return Number(v || 0).toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })
}

function progressStatus(status) {
  if (status === 'EXCEEDED') return 'error'
  if (status === 'WARNING') return 'warning'
  return 'success'
}

async function loadAll() {
  loading.value = true
  try {
    const [b, m, t] = await Promise.all([
      ledgerApi.getBudgets(selectedMonth.value),
      ledgerApi.monthlyReport(selectedMonth.value),
      ledgerApi.trendReport(12),
    ])
    budgets.value = b
    monthly.value = m
    trend.value = t || []
  } catch (err) {
    message.error(err.message)
  } finally {
    loading.value = false
  }
}

onMounted(loadAll)
watch(selectedMonth, loadAll)

function openBudgetModal() {
  budgetFormTotal.value = budgets.value.totalBudget?.amount ? Number(budgets.value.totalBudget.amount) : null
  budgetFormItems.value = (budgets.value.categories || []).map((c) => ({
    categoryId: c.categoryId,
    categoryName: c.categoryName,
    categoryIcon: c.categoryIcon,
    amount: c.amount ? Number(c.amount) : null,
  }))
  budgetModalOpen.value = true
}

async function saveBudgets() {
  try {
    await ledgerApi.saveBudgets({
      month: selectedMonth.value,
      totalAmount: budgetFormTotal.value || 0,
      items: budgetFormItems.value.map((i) => ({
        categoryId: i.categoryId,
        amount: i.amount || 0,
      })),
    })
    budgetModalOpen.value = false
    message.success('预算已保存')
    await loadAll()
  } catch (err) {
    message.error(err.message)
  }
}

async function copyFromPrevMonth() {
  const [y, m] = selectedMonth.value.split('-').map(Number)
  const prev = m === 1 ? `${y - 1}-12` : `${y}-${String(m - 1).padStart(2, '0')}`
  try {
    await ledgerApi.copyBudgets(prev, selectedMonth.value)
    message.success(`已从 ${prev} 复制预算`)
    await loadAll()
  } catch (err) {
    message.error(err.message)
  }
}

function exportCsv() {
  const year = Number(selectedMonth.value.slice(0, 4))
  window.open(ledgerApi.exportCsvUrl(year), '_blank')
}

// SVG 环形图切片计算
const donutSlices = computed(() => {
  const items = monthly.value.expenseByCategory || []
  const total = items.reduce((s, i) => s + Number(i.amount || 0), 0)
  if (!total) return []
  const r = 64
  const c = 2 * Math.PI * r
  let offset = 0
  return items.map((item, idx) => {
    const val = Number(item.amount || 0)
    const len = (val / total) * c
    const slice = {
      ...item,
      color: palette[idx % palette.length],
      dasharray: `${len} ${c - len}`,
      dashoffset: -offset,
    }
    offset += len
    return slice
  })
})

// SVG 12月柱状趋势图
const trendMax = computed(() => {
  const m = trend.value.reduce((mx, p) => Math.max(mx, Number(p.income || 0), Number(p.expense || 0)), 0)
  return m > 0 ? m : 100
})

const configuredCatBudgets = computed(() =>
  (budgets.value.categories || []).filter((c) => c.amount && Number(c.amount) > 0)
)
</script>

<template>
  <div class="br-wrap">
    <!-- 顶部月份与操作 -->
    <div class="br-toolbar">
      <div style="display: flex; align-items: center; gap: 10px">
        <NInput v-model:value="selectedMonth" type="month" size="small" style="width: 150px" />
        <NButton size="small" @click="copyFromPrevMonth">复制上月预算</NButton>
        <NButton size="small" type="primary" @click="openBudgetModal">设置预算</NButton>
      </div>
      <NButton size="small" @click="exportCsv">导出年度 CSV</NButton>
    </div>

    <!-- 月度概览 KPI -->
    <div class="br-kpis">
      <NCard size="small">
        <div class="kpi-label">本月收入</div>
        <div class="kpi-num income">+¥{{ formatMoney(monthly.totalIncome) }}</div>
      </NCard>
      <NCard size="small">
        <div class="kpi-label">本月支出</div>
        <div class="kpi-num expense">-¥{{ formatMoney(monthly.totalExpense) }}</div>
      </NCard>
      <NCard size="small">
        <div class="kpi-label">本月结余</div>
        <div class="kpi-num">¥{{ formatMoney(monthly.balance) }}</div>
      </NCard>
      <NCard size="small">
        <div class="kpi-label">储蓄率</div>
        <div class="kpi-num">{{ monthly.savingsRate }}%</div>
      </NCard>
    </div>

    <!-- 预算进度 -->
    <NCard title="月度预算执行" size="small">
      <div v-if="budgets.totalBudget?.amount" class="budget-row">
        <div class="budget-head">
          <span><strong>月度总预算</strong></span>
          <span>
            ¥{{ formatMoney(budgets.totalBudget.spent) }} / ¥{{ formatMoney(budgets.totalBudget.amount) }}
            ({{ budgets.totalBudget.percent }}%)
          </span>
        </div>
        <NProgress
          type="line"
          :percentage="Math.min(100, Number(budgets.totalBudget.percent || 0))"
          :status="progressStatus(budgets.totalBudget.status)"
          :show-indicator="false"
        />
      </div>
      <div v-else class="muted" style="font-size: 13px; margin-bottom: 8px">
        暂未设置月度总预算，点击「设置预算」即可开启 80% / 100% 管家提醒。
      </div>

      <div v-if="configuredCatBudgets.length" class="cat-budget-grid">
        <div v-for="c in configuredCatBudgets" :key="c.categoryId" class="budget-row">
          <div class="budget-head">
            <span>{{ c.categoryIcon }} {{ c.categoryName }}</span>
            <span>¥{{ formatMoney(c.spent) }} / ¥{{ formatMoney(c.amount) }} ({{ c.percent }}%)</span>
          </div>
          <NProgress
            type="line"
            :percentage="Math.min(100, Number(c.percent || 0))"
            :status="progressStatus(c.status)"
            :show-indicator="false"
          />
        </div>
      </div>
    </NCard>

    <!-- 分类占比 + 商户 Top 10 -->
    <div class="br-grid-2">
      <NCard title="支出分类占比（点击下钻）" size="small">
        <div v-if="donutSlices.length" class="donut-wrap">
          <svg width="168" height="168" viewBox="0 0 168 168">
            <circle cx="84" cy="84" r="64" fill="none" stroke="var(--border-color)" stroke-width="22" />
            <circle
              v-for="s in donutSlices"
              :key="s.categoryId"
              cx="84"
              cy="84"
              r="64"
              fill="none"
              :stroke="s.color"
              stroke-width="22"
              :stroke-dasharray="s.dasharray"
              :stroke-dashoffset="s.dashoffset"
              transform="rotate(-90 84 84)"
              style="cursor: pointer"
              @click="emit('drill-category', { month: selectedMonth, categoryId: s.categoryId })"
            />
          </svg>
          <div class="donut-legend">
            <div
              v-for="s in donutSlices"
              :key="s.categoryId"
              class="legend-row"
              @click="emit('drill-category', { month: selectedMonth, categoryId: s.categoryId })"
            >
              <span class="dot" :style="{ background: s.color }" />
              <span class="legend-name">{{ s.categoryIcon }} {{ s.categoryName }}</span>
              <span class="legend-val">¥{{ formatMoney(s.amount) }} ({{ s.percent }}%)</span>
            </div>
          </div>
        </div>
        <NEmpty v-else description="本月暂无支出" />
      </NCard>

      <NCard title="商户支出 Top 10" size="small">
        <div v-if="monthly.topMerchants?.length" class="merchant-list">
          <div v-for="(m, idx) in monthly.topMerchants" :key="m.merchant" class="merchant-row">
            <span>
              <NTag size="tiny" :bordered="false">{{ idx + 1 }}</NTag>
              {{ m.merchant }}
              <span class="muted">({{ m.count }}笔)</span>
            </span>
            <strong>¥{{ formatMoney(m.amount) }}</strong>
          </div>
        </div>
        <NEmpty v-else description="暂无商户记录" />
      </NCard>
    </div>

    <!-- 近 12 个月趋势 SVG -->
    <NCard title="近 12 个月收支趋势" size="small">
      <svg v-if="trend.length" viewBox="0 0 720 180" style="width: 100%; height: 180px">
        <g v-for="(p, idx) in trend" :key="p.month">
          <rect
            :x="24 + idx * 58"
            :y="145 - (Number(p.income || 0) / trendMax) * 120"
            width="18"
            :height="Math.max(2, (Number(p.income || 0) / trendMax) * 120)"
            fill="#18a058"
            rx="3"
          >
            <title>{{ p.month }} 收入 ¥{{ formatMoney(p.income) }}</title>
          </rect>
          <rect
            :x="44 + idx * 58"
            :y="145 - (Number(p.expense || 0) / trendMax) * 120"
            width="18"
            :height="Math.max(2, (Number(p.expense || 0) / trendMax) * 120)"
            fill="#d03050"
            rx="3"
          >
            <title>{{ p.month }} 支出 ¥{{ formatMoney(p.expense) }}</title>
          </rect>
          <text :x="42 + idx * 58" y="166" font-size="10" text-anchor="middle" fill="currentColor" opacity="0.65">
            {{ p.month.slice(5) }}月
          </text>
        </g>
      </svg>
    </NCard>

    <!-- 设置预算弹窗 -->
    <NModal v-model:show="budgetModalOpen" preset="card" :title="`设置 ${selectedMonth} 预算`" style="width: 480px; max-width: 94vw">
      <div class="budget-form">
        <div class="budget-form-row">
          <span><strong>月度总预算</strong></span>
          <NInputNumber v-model:value="budgetFormTotal" :min="0" :precision="2" placeholder="不限" style="width: 180px" />
        </div>
        <div v-for="item in budgetFormItems" :key="item.categoryId" class="budget-form-row">
          <span>{{ item.categoryIcon }} {{ item.categoryName }}</span>
          <NInputNumber v-model:value="item.amount" :min="0" :precision="2" placeholder="不限" style="width: 180px" />
        </div>
      </div>
      <template #footer>
        <div style="display: flex; justify-content: flex-end; gap: 8px">
          <NButton @click="budgetModalOpen = false">取消</NButton>
          <NButton type="primary" @click="saveBudgets">保存</NButton>
        </div>
      </template>
    </NModal>
  </div>
</template>

<style scoped>
.br-wrap { display: flex; flex-direction: column; gap: 12px; }
.br-toolbar { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 8px; }
.br-kpis { display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 10px; }
.kpi-label { font-size: 12px; color: var(--text-secondary); }
.kpi-num { font-size: 20px; font-weight: 700; margin-top: 4px; }
.income { color: #18a058; }
.expense { color: #d03050; }
.budget-row { display: flex; flex-direction: column; gap: 4px; margin-bottom: 10px; }
.budget-head { display: flex; justify-content: space-between; font-size: 13px; }
.cat-budget-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(260px, 1fr)); gap: 10px; margin-top: 8px; }
.br-grid-2 { display: grid; grid-template-columns: repeat(auto-fit, minmax(300px, 1fr)); gap: 12px; }
.donut-wrap { display: flex; flex-wrap: wrap; align-items: center; gap: 16px; }
.donut-legend { flex: 1; display: flex; flex-direction: column; gap: 6px; min-width: 180px; }
.legend-row { display: flex; align-items: center; gap: 6px; font-size: 13px; cursor: pointer; }
.legend-row:hover { opacity: 0.8; }
.dot { width: 10px; height: 10px; border-radius: 50%; flex-shrink: 0; }
.legend-name { flex: 1; }
.legend-val { font-weight: 600; }
.merchant-list { display: flex; flex-direction: column; gap: 8px; }
.merchant-row { display: flex; justify-content: space-between; font-size: 13px; }
.muted { color: var(--text-secondary); }
.budget-form { display: flex; flex-direction: column; gap: 8px; max-height: 380px; overflow-y: auto; }
.budget-form-row { display: flex; justify-content: space-between; align-items: center; }
</style>
