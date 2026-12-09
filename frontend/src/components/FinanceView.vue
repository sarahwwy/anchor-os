<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import {
  NButton,
  NCard,
  NEmpty,
  NImage,
  NImageGroup,
  NInput,
  NInputNumber,
  NModal,
  NSelect,
  NSwitch,
  NTab,
  NTabs,
  NTag,
  useMessage,
} from 'naive-ui'
import { api } from '../api/client'
import { ledgerApi } from '../api/ledger'
import LedgerView from './LedgerView.vue'

const props = defineProps({
  initialTab: { type: String, default: '' },
  snapshots: { type: Array, default: () => [] },
  subscriptions: { type: Array, default: () => [] },
  documents: { type: Array, default: () => [] },
})

const emit = defineEmits([
  'save-snapshot',
  'delete-snapshot',
  'create-subscription',
  'update-subscription',
  'delete-subscription',
  'create-document',
  'update-document',
  'delete-document',
])

const message = useMessage()
const activeTab = ref(props.initialTab || 'snapshots')
const runwayLedger = ref({ hasLedgerData: false, avgMonthlyExpense: null })

async function loadRunwayLedger() {
  try {
    runwayLedger.value = await ledgerApi.getRunwayExpense()
  } catch {
    // ignore
  }
}

onMounted(loadRunwayLedger)

watch(
  () => props.initialTab,
  (val) => {
    if (val) activeTab.value = val
  }
)

// ==================== KPI & Chart Computed ====================
const latestSnapshot = computed(() =>
  props.snapshots.length ? props.snapshots[props.snapshots.length - 1] : null
)

const latestNetWorth = computed(() => {
  if (!latestSnapshot.value) return 0
  return (
    (latestSnapshot.value.cashAmount || 0) +
    (latestSnapshot.value.investmentAmount || 0) -
    (latestSnapshot.value.debtAmount || 0)
  )
})

const effectiveMonthlyExpense = computed(() => {
  if (runwayLedger.value?.hasLedgerData && Number(runwayLedger.value.avgMonthlyExpense) > 0) {
    return Number(runwayLedger.value.avgMonthlyExpense)
  }
  return latestSnapshot.value?.monthlyExpense || 0
})

const runwayMonths = computed(() => {
  if (!effectiveMonthlyExpense.value) return null
  return (Math.max(0, latestNetWorth.value) / effectiveMonthlyExpense.value).toFixed(1)
})

const activeSubscriptions = computed(() => props.subscriptions.filter((s) => s.active))

const monthlySubCost = computed(() => {
  return activeSubscriptions.value.reduce((sum, s) => {
    const monthly = s.billingCycle === 'YEARLY' ? (s.amount || 0) / 12 : s.amount || 0
    return sum + monthly
  }, 0)
})

function formatMoney(v) {
  const num = Number(v || 0)
  return num.toLocaleString('zh-CN', { maximumFractionDigits: 0 })
}

// Pure SVG Net-Worth Trend Chart
const svgW = 760
const svgH = 190
const padL = 62
const padR = 24
const padT = 22
const padB = 32
const plotW = svgW - padL - padR
const plotH = svgH - padT - padB

const netWorthSeries = computed(() =>
  props.snapshots.map((s) => ({
    month: s.snapshotMonth,
    netWorth: (s.cashAmount || 0) + (s.investmentAmount || 0) - (s.debtAmount || 0),
    cash: s.cashAmount || 0,
    investment: s.investmentAmount || 0,
  }))
)

const yRange = computed(() => {
  if (!netWorthSeries.value.length) return { min: 0, max: 100000 }
  const vals = netWorthSeries.value.map((p) => p.netWorth)
  const rawMin = Math.min(...vals)
  const rawMax = Math.max(...vals)
  const spread = Math.max(rawMax - rawMin, rawMax * 0.15, 10000)
  return {
    min: Math.max(0, Math.floor((rawMin - spread * 0.25) / 1000) * 1000),
    max: Math.ceil((rawMax + spread * 0.2) / 1000) * 1000,
  }
})

function xAt(idx) {
  const n = netWorthSeries.value.length
  if (n <= 1) return padL + plotW / 2
  return padL + (idx * plotW) / (n - 1)
}

function yAt(val) {
  const { min, max } = yRange.value
  const span = Math.max(max - min, 1)
  return padT + plotH - ((val - min) / span) * plotH
}

const linePoints = computed(() =>
  netWorthSeries.value.map((p, i) => `${xAt(i).toFixed(1)},${yAt(p.netWorth).toFixed(1)}`).join(' ')
)

const areaPoints = computed(() => {
  if (netWorthSeries.value.length < 2) return ''
  const firstX = xAt(0).toFixed(1)
  const lastX = xAt(netWorthSeries.value.length - 1).toFixed(1)
  return `${firstX},${padT + plotH} ${linePoints.value} ${lastX},${padT + plotH}`
})

// ==================== Snapshot Modal ====================
const showSnapModal = ref(false)
const snapForm = ref({
  snapshotMonth: '',
  cashAmount: 0,
  investmentAmount: 0,
  debtAmount: 0,
  monthlyExpense: 7000,
  notes: '',
})

function openCreateSnapshot() {
  const now = new Date()
  const ym = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
  const base = latestSnapshot.value
  snapForm.value = {
    snapshotMonth: ym,
    cashAmount: base?.cashAmount ?? 50000,
    investmentAmount: base?.investmentAmount ?? 50000,
    debtAmount: base?.debtAmount ?? 0,
    monthlyExpense: base?.monthlyExpense ?? 7000,
    notes: '',
  }
  showSnapModal.value = true
}

function openEditSnapshot(s) {
  snapForm.value = {
    snapshotMonth: s.snapshotMonth,
    cashAmount: s.cashAmount ?? 0,
    investmentAmount: s.investmentAmount ?? 0,
    debtAmount: s.debtAmount ?? 0,
    monthlyExpense: s.monthlyExpense ?? 0,
    notes: s.notes || '',
  }
  showSnapModal.value = true
}

function submitSnapshot() {
  emit('save-snapshot', {
    snapshotMonth: snapForm.value.snapshotMonth,
    cashAmount: Number(snapForm.value.cashAmount) || 0,
    investmentAmount: Number(snapForm.value.investmentAmount) || 0,
    debtAmount: Number(snapForm.value.debtAmount) || 0,
    monthlyExpense: Number(snapForm.value.monthlyExpense) || 0,
    notes: snapForm.value.notes.trim(),
  })
  showSnapModal.value = false
}

// ==================== Subscription Modal ====================
const cycleOptions = [
  { value: 'MONTHLY', label: '按月扣费' },
  { value: 'YEARLY', label: '按年扣费' },
]

const showSubModal = ref(false)
const editingSubId = ref(null)
const subForm = ref({
  name: '',
  category: '云服务',
  amount: 20,
  billingCycle: 'MONTHLY',
  nextBillingDate: '',
  active: true,
  notes: '',
})

function openCreateSub() {
  editingSubId.value = null
  subForm.value = {
    name: '',
    category: '开发工具',
    amount: 30,
    billingCycle: 'MONTHLY',
    nextBillingDate: new Date().toISOString().slice(0, 10),
    active: true,
    notes: '',
  }
  showSubModal.value = true
}

function openEditSub(sub) {
  editingSubId.value = sub.id
  subForm.value = {
    name: sub.name || '',
    category: sub.category || '',
    amount: sub.amount ?? 0,
    billingCycle: sub.billingCycle || 'MONTHLY',
    nextBillingDate: sub.nextBillingDate || '',
    active: Boolean(sub.active),
    notes: sub.notes || '',
  }
  showSubModal.value = true
}

function submitSub() {
  if (!subForm.value.name.trim()) return
  const payload = {
    name: subForm.value.name.trim(),
    category: subForm.value.category.trim(),
    amount: Number(subForm.value.amount) || 0,
    billingCycle: subForm.value.billingCycle,
    nextBillingDate: subForm.value.nextBillingDate || null,
    active: Boolean(subForm.value.active),
    notes: subForm.value.notes.trim(),
  }
  if (editingSubId.value) {
    emit('update-subscription', { id: editingSubId.value, ...payload })
  } else {
    emit('create-subscription', payload)
  }
  showSubModal.value = false
}

function toggleSubActive(sub) {
  emit('update-subscription', {
    id: sub.id,
    name: sub.name,
    category: sub.category,
    amount: sub.amount,
    billingCycle: sub.billingCycle,
    nextBillingDate: sub.nextBillingDate,
    active: !sub.active,
    notes: sub.notes || '',
  })
}

// ==================== Tab 3: 证件 / 合同 / 保单 (V3.2) ====================
const docTypeOptions = [
  { value: 'ID_CARD', label: '身份证 / 户口' },
  { value: 'PASSPORT', label: '护照 / 通行证' },
  { value: 'LICENSE', label: '驾照 / 资质证书' },
  { value: 'INSURANCE', label: '保单 / 医疗重疾险' },
  { value: 'CONTRACT', label: '租房 / 重要合同' },
  { value: 'OTHER', label: '其他证件档案' },
]

function docTypeLabel(t) {
  return docTypeOptions.find((x) => x.value === t)?.label || t
}

function docDaysLeft(expiryDate) {
  if (!expiryDate) return null
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  const [y, m, d] = String(expiryDate).split('-').map(Number)
  if (!y || !m || !d) return null
  return Math.round((new Date(y, m - 1, d) - today) / (1000 * 60 * 60 * 24))
}

function docCountdownBadge(doc) {
  const days = docDaysLeft(doc.expiryDate)
  if (days === null) return { text: '长期有效', type: 'default' }
  if (days < 0) return { text: `已过期 ${Math.abs(days)} 天`, type: 'error' }
  if (days === 0) return { text: '今天到期', type: 'error' }
  if (days <= 30) return { text: `剩 ${days} 天到期`, type: 'error' }
  if (days <= (doc.remindDaysBefore || 60)) return { text: `剩 ${days} 天到期`, type: 'warning' }
  return { text: `有效 (${days}天)`, type: 'success' }
}

function splitAttachments(raw) {
  if (!raw) return []
  return String(raw).split(',').map((s) => s.trim()).filter(Boolean)
}

function isImageUrl(u) {
  return /\.(png|jpe?g|webp|gif)$/i.test(u)
}

const showDocModal = ref(false)
const editingDocId = ref(null)
const uploadingDoc = ref(false)
const docForm = ref({
  docType: 'CONTRACT',
  title: '',
  docNumber: '',
  issuer: '',
  issueDate: '',
  expiryDate: '',
  remindDaysBefore: 60,
  attachments: [],
  notes: '',
})

function openCreateDoc() {
  editingDocId.value = null
  docForm.value = {
    docType: 'CONTRACT',
    title: '',
    docNumber: '',
    issuer: '',
    issueDate: '',
    expiryDate: '',
    remindDaysBefore: 60,
    attachments: [],
    notes: '',
  }
  showDocModal.value = true
}

function openEditDoc(doc) {
  editingDocId.value = doc.id
  docForm.value = {
    docType: doc.docType || 'OTHER',
    title: doc.title || '',
    docNumber: doc.docNumber || '',
    issuer: doc.issuer || '',
    issueDate: doc.issueDate || '',
    expiryDate: doc.expiryDate || '',
    remindDaysBefore: doc.remindDaysBefore || 60,
    attachments: splitAttachments(doc.attachmentUrls),
    notes: doc.notes || '',
  }
  showDocModal.value = true
}

async function handleDocUpload(e) {
  const file = e.target.files?.[0]
  if (!file) return
  uploadingDoc.value = true
  try {
    const res = await api.uploadFile(file)
    docForm.value.attachments.push(res.url)
    message.success('扫描件上传成功')
  } catch (err) {
    message.error(err.message || '附件上传失败')
  } finally {
    uploadingDoc.value = false
    e.target.value = ''
  }
}

function submitDoc() {
  if (!docForm.value.title.trim()) return
  const payload = {
    docType: docForm.value.docType,
    title: docForm.value.title.trim(),
    docNumber: docForm.value.docNumber.trim(),
    issuer: docForm.value.issuer.trim(),
    issueDate: docForm.value.issueDate || null,
    expiryDate: docForm.value.expiryDate || null,
    remindDaysBefore: Number(docForm.value.remindDaysBefore) || 60,
    attachmentUrls: docForm.value.attachments.join(','),
    notes: docForm.value.notes.trim(),
  }
  if (editingDocId.value) {
    emit('update-document', { id: editingDocId.value, ...payload })
  } else {
    emit('create-document', payload)
  }
  showDocModal.value = false
}
</script>

<template>
  <div class="section-stack">
    <!-- 顶部 3 项核心财务安全垫指标 -->
    <div class="grid-3">
      <NCard :bordered="true" content-style="padding: 18px 20px;">
        <div class="muted" style="font-size: 12.5px; margin-bottom: 4px">最新净资产（安全垫）</div>
        <div class="tnum" style="font-size: 24px; font-weight: 600; color: var(--brand)">
          ¥{{ formatMoney(latestNetWorth) }}
        </div>
        <div v-if="latestSnapshot" class="muted tnum" style="font-size: 12px; margin-top: 4px">
          现金 ¥{{ formatMoney(latestSnapshot.cashAmount) }} · 投资 ¥{{ formatMoney(latestSnapshot.investmentAmount) }}
        </div>
        <div v-else class="muted" style="font-size: 12px; margin-top: 4px">记录首月盘点即可生成安全垫</div>
      </NCard>

      <NCard :bordered="true" content-style="padding: 18px 20px;">
        <div class="muted" style="font-size: 12.5px; margin-bottom: 4px">财务自由跑道 (Runway)</div>
        <div class="tnum" style="font-size: 24px; font-weight: 600; color: var(--ok-ink)">
          {{ runwayMonths ? `${runwayMonths} 个月` : '-' }}
        </div>
        <div class="muted tnum" style="font-size: 12px; margin-top: 4px">
          按月均生活支出 ¥{{ formatMoney(latestSnapshot?.monthlyExpense || 0) }} 估算
        </div>
      </NCard>

      <NCard :bordered="true" content-style="padding: 18px 20px;">
        <div class="muted" style="font-size: 12.5px; margin-bottom: 4px">折合月均固定订阅</div>
        <div class="tnum" style="font-size: 24px; font-weight: 600">
          ¥{{ monthlySubCost.toFixed(0) }} <span class="muted" style="font-size: 13px; font-weight: 400">/月</span>
        </div>
        <div class="muted tnum" style="font-size: 12px; margin-top: 4px">
          生效中 {{ activeSubscriptions.length }} 项 · 证件保单 {{ documents.length }} 份
        </div>
      </NCard>
    </div>

    <!-- 域内 3 标签切换 -->
    <div class="flex-between" style="flex-wrap: wrap; gap: 10px">
      <NTabs v-model:value="activeTab" type="segment" size="small" style="width: 580px; max-width: 100%">
        <NTab name="snapshots">月度资产快照 ({{ snapshots.length }})</NTab>
        <NTab name="ledger">收支记账</NTab>
        <NTab name="subscriptions">固定订阅清单 ({{ subscriptions.length }})</NTab>
        <NTab name="documents">证件合同保单 ({{ documents.length }})</NTab>
      </NTabs>

      <NButton v-if="activeTab === 'snapshots'" type="primary" size="small" @click="openCreateSnapshot">
        + 记录本月盘点
      </NButton>
      <NButton v-else-if="activeTab === 'subscriptions'" type="primary" size="small" @click="openCreateSub">
        + 新增固定订阅
      </NButton>
      <NButton v-else-if="activeTab === 'documents'" type="primary" size="small" @click="openCreateDoc">
        + 登记证件/合同/保单
      </NButton>
    </div>

    <!-- Tab 1: 月度资产快照与净资产趋势 -->
    <template v-if="activeTab === 'snapshots'">
      <NCard v-if="netWorthSeries.length > 0" :bordered="true" content-style="padding: 20px;">
        <div class="flex-between" style="margin-bottom: 12px">
          <div>
            <h3 style="margin: 0; font-size: 15.5px; font-weight: 600">净资产趋势曲线</h3>
            <p class="muted" style="margin: 2px 0 0; font-size: 12.5px">
              不必记碎账，每月花 3 分钟核对余额，看见安全垫稳步增厚
            </p>
          </div>
          <NTag size="small" type="info" :bordered="false" class="tnum">
            共 {{ netWorthSeries.length }} 期盘点
          </NTag>
        </div>

        <div style="width: 100%; overflow-x: auto">
          <svg
            :viewBox="`0 0 ${svgW} ${svgH}`"
            style="width: 100%; min-width: 560px; height: auto; display: block"
            role="img"
            aria-label="月度净资产趋势图"
          >
            <template v-for="(ratio, idx) in [0, 0.5, 1]" :key="idx">
              <line
                :x1="padL"
                :y1="padT + plotH * (1 - ratio)"
                :x2="svgW - padR"
                :y2="padT + plotH * (1 - ratio)"
                stroke="var(--line)"
                stroke-dasharray="3 4"
              />
              <text
                :x="padL - 8"
                :y="padT + plotH * (1 - ratio) + 4"
                text-anchor="end"
                font-size="11.5"
                fill="var(--ink-3)"
              >
                {{ Math.round((yRange.min + (yRange.max - yRange.min) * ratio) / 1000) }}k
              </text>
            </template>

            <polygon v-if="areaPoints" :points="areaPoints" fill="var(--brand-soft)" opacity="0.7" />
            <polyline
              v-if="linePoints"
              :points="linePoints"
              fill="none"
              stroke="var(--brand)"
              stroke-width="2.4"
              stroke-linecap="round"
              stroke-linejoin="round"
            />

            <template v-for="(p, i) in netWorthSeries" :key="p.month">
              <circle
                :cx="xAt(i).toFixed(1)"
                :cy="yAt(p.netWorth).toFixed(1)"
                r="4.2"
                fill="var(--bg-surface)"
                stroke="var(--brand)"
                stroke-width="2.2"
              >
                <title>{{ p.month }} · 净资产 ¥{{ formatMoney(p.netWorth) }}</title>
              </circle>
              <text
                :x="xAt(i).toFixed(1)"
                :y="svgH - 8"
                text-anchor="middle"
                font-size="12"
                fill="var(--ink-3)"
              >
                {{ p.month }}
              </text>
            </template>
          </svg>
        </div>
      </NCard>

      <NCard v-if="snapshots.length === 0">
        <NEmpty description="暂无月度资产快照，点击右上角「+ 记录本月盘点」开始" />
      </NCard>

      <NCard v-else :bordered="true" content-style="padding: 18px 20px;">
        <div class="data-table-wrap">
          <table class="data-table">
            <thead>
              <tr>
                <th>月份</th>
                <th style="text-align: right">流动现金</th>
                <th style="text-align: right">理财投资</th>
                <th style="text-align: right">待还负债</th>
                <th style="text-align: right">净资产</th>
                <th style="text-align: right">月支出</th>
                <th>备注</th>
                <th style="text-align: right">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="s in [...snapshots].reverse()" :key="s.id">
                <td class="tnum" style="font-weight: 600">{{ s.snapshotMonth }}</td>
                <td class="tnum" style="text-align: right">¥{{ formatMoney(s.cashAmount) }}</td>
                <td class="tnum" style="text-align: right">¥{{ formatMoney(s.investmentAmount) }}</td>
                <td class="tnum muted" style="text-align: right">¥{{ formatMoney(s.debtAmount) }}</td>
                <td class="tnum" style="text-align: right; font-weight: 600; color: var(--brand)">
                  ¥{{ formatMoney((s.cashAmount || 0) + (s.investmentAmount || 0) - (s.debtAmount || 0)) }}
                </td>
                <td class="tnum secondary" style="text-align: right">¥{{ formatMoney(s.monthlyExpense) }}</td>
                <td class="secondary" style="max-width: 240px; font-size: 12.5px">{{ s.notes || '-' }}</td>
                <td style="text-align: right">
                  <div class="flex-row" style="justify-content: flex-end; gap: 4px">
                    <NButton size="tiny" @click="openEditSnapshot(s)">编辑</NButton>
                    <NButton size="tiny" quaternary type="error" @click="emit('delete-snapshot', s.id)">删除</NButton>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </NCard>
    </template>

    <!-- Tab 2: 固定订阅清单 -->
    <template v-else-if="activeTab === 'subscriptions'">
      <NCard v-if="subscriptions.length === 0">
        <NEmpty description="暂无固定订阅项，把每月/每年自动扣费的服务登记进来吧" />
      </NCard>
      <div v-else class="grid-2">
        <NCard v-for="sub in subscriptions" :key="sub.id" :bordered="true" content-style="padding: 18px 20px;">
          <div class="flex-between-start" style="margin-bottom: 8px">
            <div>
              <div class="flex-row" style="gap: 8px; margin-bottom: 4px">
                <strong style="font-size: 15px">{{ sub.name }}</strong>
                <NTag size="small" :bordered="false" :type="sub.active ? 'success' : 'default'">
                  {{ sub.active ? '生效中' : '已暂停' }}
                </NTag>
                <NTag v-if="sub.category" size="tiny" :bordered="false">{{ sub.category }}</NTag>
              </div>
              <div class="tnum" style="font-size: 18px; font-weight: 600; color: var(--brand)">
                ¥{{ sub.amount }}
                <span class="muted" style="font-size: 12.5px; font-weight: 400">
                  / {{ sub.billingCycle === 'YEARLY' ? '年' : '月' }}
                </span>
              </div>
            </div>

            <div class="flex-row" style="gap: 4px">
              <NButton size="tiny" @click="toggleSubActive(sub)">
                {{ sub.active ? '暂停' : '启用' }}
              </NButton>
              <NButton
                size="tiny"
                type="primary"
                secondary
                @click="async () => {
                  try {
                    const r = await ledgerApi.confirmSubscription(sub.id, {})
                    message.success(r.alreadySynced ? '本期已记过账' : '已确认扣款并写入记账')
                    loadRunwayLedger()
                  } catch (e) { message.error(e.message) }
                }"
              >
                确认扣款记账
              </NButton>
              <NButton size="tiny" @click="openEditSub(sub)">编辑</NButton>
              <NButton size="tiny" quaternary type="error" @click="emit('delete-subscription', sub.id)">删除</NButton>
            </div>
          </div>

          <div class="muted tnum" style="font-size: 12.5px">
            <span v-if="sub.nextBillingDate">下次续费日：{{ sub.nextBillingDate }}</span>
            <span v-if="sub.notes"> · {{ sub.notes }}</span>
          </div>
        </NCard>
      </div>
    </template>

    <!-- Tab 3: 证件 / 合同 / 保单到期管家 (V3.2) -->
    <template v-else-if="activeTab === 'documents'">
      <NCard v-if="documents.length === 0">
        <NEmpty description="暂无重要证件/合同/保单记录，把护照、驾照、租房合同和保单存进来防遗忘" />
      </NCard>
      <div v-else class="grid-2">
        <NCard v-for="doc in documents" :key="doc.id" :bordered="true" content-style="padding: 18px 20px;">
          <div class="flex-between-start" style="margin-bottom: 8px; gap: 10px">
            <div style="min-width: 0; flex: 1">
              <div class="flex-row" style="gap: 6px; flex-wrap: wrap; margin-bottom: 4px">
                <NTag size="small" type="info" :bordered="false">{{ docTypeLabel(doc.docType) }}</NTag>
                <NTag size="small" :type="docCountdownBadge(doc).type" :bordered="false" class="tnum">
                  {{ docCountdownBadge(doc).text }}
                </NTag>
              </div>
              <strong style="font-size: 15px">{{ doc.title }}</strong>
            </div>

            <div class="flex-row" style="gap: 4px; flex-shrink: 0">
              <NButton size="tiny" @click="openEditDoc(doc)">编辑</NButton>
              <NButton size="tiny" quaternary type="error" @click="emit('delete-document', doc.id)">删除</NButton>
            </div>
          </div>

          <div class="muted tnum" style="font-size: 12.5px; display: flex; flex-direction: column; gap: 4px">
            <div v-if="doc.docNumber || doc.issuer">
              <span v-if="doc.docNumber">编号：{{ doc.docNumber }}</span>
              <span v-if="doc.docNumber && doc.issuer"> · </span>
              <span v-if="doc.issuer">机构：{{ doc.issuer }}</span>
            </div>
            <div v-if="doc.expiryDate">
              有效期至：<strong>{{ doc.expiryDate }}</strong>（提前 {{ doc.remindDaysBefore || 60 }} 天提醒）
            </div>
            <div v-if="doc.notes" class="secondary">{{ doc.notes }}</div>
          </div>

          <div
            v-if="splitAttachments(doc.attachmentUrls).length > 0"
            style="margin-top: 10px; padding-top: 10px; border-top: 1px solid var(--line)"
          >
            <NImageGroup>
              <div class="flex-row" style="gap: 8px; flex-wrap: wrap">
                <template v-for="(url, idx) in splitAttachments(doc.attachmentUrls)" :key="idx">
                  <NImage
                    v-if="isImageUrl(url)"
                    :src="url"
                    width="64"
                    height="64"
                    object-fit="cover"
                    style="border-radius: 6px; border: 1px solid var(--line)"
                  />
                  <a v-else :href="url" target="_blank" rel="noopener noreferrer" class="panel-soft" style="padding: 6px 10px; font-size: 12px">
                    📄 附件 {{ idx + 1 }}
                  </a>
                </template>
              </div>
            </NImageGroup>
          </div>
        </NCard>
      </div>
    </template>

    <!-- Tab: 收支记账 -->
    <LedgerView v-if="activeTab === 'ledger'" />

    <!-- 弹窗 1：月度资产盘点 -->
    <NModal v-model:show="showSnapModal" preset="card" title="记录月度资产盘点" style="width: min(520px, 94vw)">
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div class="grid-2">
          <div>
            <label class="field-label">盘点月份 (YYYY-MM)</label>
            <input v-model="snapForm.snapshotMonth" type="month" class="field" />
          </div>
          <div>
            <div style="display: flex; justify-content: space-between; align-items: center">
              <label class="field-label">本月生活总支出 (元)</label>
              <NButton
                text
                size="tiny"
                type="primary"
                @click="async () => {
                  try {
                    const r = await ledgerApi.monthlyReport(snapForm.snapshotMonth)
                    snapForm.monthlyExpense = Number(r.totalExpense || 0)
                    message.success('已填入记账本月支出')
                  } catch (e) { message.error(e.message) }
                }"
              >
                填入记账支出
              </NButton>
            </div>
            <NInputNumber v-model:value="snapForm.monthlyExpense" :min="0" :step="500" style="width: 100%" />
          </div>
        </div>

        <div class="grid-3">
          <div>
            <label class="field-label">流动现金 (元)</label>
            <NInputNumber v-model:value="snapForm.cashAmount" :min="0" :step="1000" style="width: 100%" />
          </div>
          <div>
            <label class="field-label">理财投资 (元)</label>
            <NInputNumber v-model:value="snapForm.investmentAmount" :min="0" :step="1000" style="width: 100%" />
          </div>
          <div>
            <label class="field-label">待还负债 (元)</label>
            <NInputNumber v-model:value="snapForm.debtAmount" :min="0" :step="500" style="width: 100%" />
          </div>
        </div>

        <div>
          <label class="field-label">本月财务复盘 / 备注</label>
          <NInput v-model:value="snapForm.notes" type="textarea" :rows="2" placeholder="大额支出原因、定投策略或储蓄进展..." />
        </div>

        <div class="modal-actions">
          <NButton @click="showSnapModal = false">取消</NButton>
          <NButton type="primary" @click="submitSnapshot">保存快照</NButton>
        </div>
      </div>
    </NModal>

    <!-- 弹窗 2：新增 / 编辑固定订阅 -->
    <NModal
      v-model:show="showSubModal"
      preset="card"
      :title="editingSubId ? '编辑固定订阅' : '新增固定订阅'"
      style="width: min(500px, 94vw)"
    >
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div class="grid-2">
          <div>
            <label class="field-label">订阅名称 *</label>
            <NInput v-model:value="subForm.name" placeholder="例如：iCloud+ / 健身卡 / 服务器" />
          </div>
          <div>
            <label class="field-label">分类</label>
            <NInput v-model:value="subForm.category" placeholder="云服务 / 工具 / 健康 / 娱乐" />
          </div>
        </div>

        <div class="grid-2">
          <div>
            <label class="field-label">金额 (元)</label>
            <NInputNumber v-model:value="subForm.amount" :min="0" :step="10" style="width: 100%" />
          </div>
          <div>
            <label class="field-label">扣费周期</label>
            <NSelect v-model:value="subForm.billingCycle" :options="cycleOptions" />
          </div>
        </div>

        <div class="grid-2">
          <div>
            <label class="field-label">下次续费日</label>
            <input v-model="subForm.nextBillingDate" type="date" class="field" />
          </div>
          <div>
            <label class="field-label">是否生效</label>
            <div style="padding-top: 6px">
              <NSwitch v-model:value="subForm.active" />
            </div>
          </div>
        </div>

        <div>
          <label class="field-label">备注</label>
          <NInput v-model:value="subForm.notes" placeholder="用途或到期评估提醒" />
        </div>

        <div class="modal-actions">
          <NButton @click="showSubModal = false">取消</NButton>
          <NButton type="primary" :disabled="!subForm.name.trim()" @click="submitSub">保存订阅</NButton>
        </div>
      </div>
    </NModal>

    <!-- 弹窗 3：新增 / 编辑证件/合同/保单 (V3.2) -->
    <NModal
      v-model:show="showDocModal"
      preset="card"
      :title="editingDocId ? '编辑证件/合同/保单' : '登记重要证件/合同/保单'"
      style="width: min(560px, 94vw)"
    >
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div class="grid-2">
          <div>
            <label class="field-label">类型</label>
            <NSelect v-model:value="docForm.docType" :options="docTypeOptions" />
          </div>
          <div>
            <label class="field-label">名称 *</label>
            <NInput v-model:value="docForm.title" placeholder="例如：普通护照 / 租房合同 / 百万医疗险" />
          </div>
        </div>

        <div class="grid-2">
          <div>
            <label class="field-label">证件号 / 保单号（可脱敏）</label>
            <NInput v-model:value="docForm.docNumber" placeholder="例如：EJ829****" />
          </div>
          <div>
            <label class="field-label">签发机关 / 保险公司 / 房东</label>
            <NInput v-model:value="docForm.issuer" placeholder="可选" />
          </div>
        </div>

        <div class="grid-3">
          <div>
            <label class="field-label">签发 / 起效日期</label>
            <input v-model="docForm.issueDate" type="date" class="field" />
          </div>
          <div>
            <label class="field-label">到期日期</label>
            <input v-model="docForm.expiryDate" type="date" class="field" />
          </div>
          <div>
            <label class="field-label">提前提醒（天）</label>
            <NInputNumber v-model:value="docForm.remindDaysBefore" :min="1" :max="365" style="width: 100%" />
          </div>
        </div>

        <div>
          <label class="field-label">备注 / 存放位置 / 续办提示</label>
          <NInput v-model:value="docForm.notes" type="textarea" :rows="2" placeholder="例如：原件放书房抽屉，续签需提前 30 天联系房东" />
        </div>

        <div>
          <label class="field-label">电子扫描件 / PDF 附件</label>
          <div class="flex-row" style="gap: 8px; flex-wrap: wrap">
            <label class="panel-soft" style="padding: 6px 12px; cursor: pointer; font-size: 12.5px">
              {{ uploadingDoc ? '上传中...' : '+ 上传扫描件/PDF' }}
              <input type="file" accept=".png,.jpg,.jpeg,.webp,.pdf" style="display: none" @change="handleDocUpload" />
            </label>
            <NTag
              v-for="(url, idx) in docForm.attachments"
              :key="idx"
              size="small"
              closable
              @close="docForm.attachments.splice(idx, 1)"
            >
              附件 {{ idx + 1 }}
            </NTag>
          </div>
        </div>

        <div class="modal-actions">
          <NButton @click="showDocModal = false">取消</NButton>
          <NButton type="primary" :disabled="!docForm.title.trim()" @click="submitDoc">保存档案</NButton>
        </div>
      </div>
    </NModal>
  </div>
</template>
