<script setup>
import { computed, onMounted, ref } from 'vue'
import {
  NButton,
  NCard,
  NEmpty,
  NInput,
  NInputNumber,
  NModal,
  NPagination,
  NPopconfirm,
  NSelect,
  NSwitch,
  NTab,
  NTabs,
  NTag,
  useMessage,
} from 'naive-ui'
import { ledgerApi } from '../api/ledger'
import { api } from '../api/client'
import LedgerBudgetReportPanel from './LedgerBudgetReportPanel.vue'
import WechatImportModal from './WechatImportModal.vue'

const message = useMessage()
const viewMode = ref('entries') // entries | report
const importModalOpen = ref(false)

const loading = ref(false)
const accounts = ref([])
const totalBalance = ref(0)
const categories = ref([])
const recent = ref({ accountIds: [], categoryIds: [] })

const entriesData = ref({
  items: [],
  total: 0,
  page: 1,
  size: 50,
  totalIncome: 0,
  totalExpense: 0,
  balance: 0,
})

// 筛选条件
const now = new Date()
const currentMonth = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
const filterMonth = ref(currentMonth)
const filterType = ref('')
const filterAccountId = ref(null)
const filterCategoryId = ref(null)
const filterKeyword = ref('')
const filterPage = ref(1)

// 记一笔 / 编辑弹窗
const entryModalOpen = ref(false)
const editingEntryId = ref(null)
const savingEntry = ref(false)
const entryForm = ref(defaultEntryForm())

function todayStr() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

function defaultEntryForm() {
  return {
    entryType: 'EXPENSE',
    amount: null,
    entryDate: todayStr(),
    accountId: null,
    toAccountId: null,
    categoryId: null,
    merchant: '',
    note: '',
    tags: '',
    attachmentUrls: '',
  }
}

// 账户管理弹窗
const accountModalOpen = ref(false)
const editingAccountId = ref(null)
const accountForm = ref({
  name: '',
  accountType: 'EWALLET',
  initialBalance: 0,
  sortOrder: 0,
})

const accountTypeLabels = {
  CASH: '现金',
  BANK: '银行卡',
  EWALLET: '电子钱包',
  CREDIT: '信用账户',
  INVEST: '投资账户',
}

const activeAccounts = computed(() => accounts.value.filter((a) => a.active))

const prioritizedAccounts = computed(() => {
  const recentOrder = new Map(recent.value.accountIds.map((id, idx) => [id, idx]))
  return [...activeAccounts.value].sort((a, b) => {
    const ra = recentOrder.has(a.id) ? recentOrder.get(a.id) : 9999
    const rb = recentOrder.has(b.id) ? recentOrder.get(b.id) : 9999
    return ra - rb
  })
})

const filteredCategoriesForForm = computed(() => {
  const dir = entryForm.value.entryType === 'INCOME' ? 'INCOME' : 'EXPENSE'
  const recentOrder = new Map(recent.value.categoryIds.map((id, idx) => [id, idx]))
  return categories.value
    .filter((c) => c.active && c.direction === dir)
    .sort((a, b) => {
      const ra = recentOrder.has(a.id) ? recentOrder.get(a.id) : 9999
      const rb = recentOrder.has(b.id) ? recentOrder.get(b.id) : 9999
      return ra - rb
    })
})

const accountOptions = computed(() =>
  prioritizedAccounts.value.map((a) => ({
    label: `${a.name} (${accountTypeLabels[a.accountType] || a.accountType})`,
    value: a.id,
  }))
)

const allAccountFilterOptions = computed(() => [
  { label: '全部账户', value: null },
  ...accounts.value.map((a) => ({ label: a.name, value: a.id })),
])

const categoryFilterOptions = computed(() => [
  { label: '全部分类', value: null },
  ...categories.value.map((c) => ({
    label: `${c.icon || ''} ${c.name} (${c.direction === 'INCOME' ? '收' : '支'})`,
    value: c.id,
  })),
])

const groupedEntries = computed(() => {
  const groups = []
  const map = new Map()
  for (const item of entriesData.value.items || []) {
    const date = item.entryDate
    if (!map.has(date)) {
      const g = { date, items: [], income: 0, expense: 0 }
      map.set(date, g)
      groups.push(g)
    }
    const g = map.get(date)
    g.items.push(item)
    const amt = Number(item.amount || 0)
    if (item.entryType === 'INCOME') g.income += amt
    else if (item.entryType === 'EXPENSE') g.expense += amt
  }
  return groups
})

function formatMoney(v) {
  return Number(v || 0).toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })
}

async function loadMeta() {
  const [accRes, catRes, recRes] = await Promise.all([
    ledgerApi.listAccounts(),
    ledgerApi.listCategories(),
    ledgerApi.recentUsed(),
  ])
  accounts.value = accRes.items || []
  totalBalance.value = accRes.totalBalance || 0
  categories.value = catRes || []
  recent.value = recRes || { accountIds: [], categoryIds: [] }
}

async function loadEntries() {
  loading.value = true
  try {
    entriesData.value = await ledgerApi.listEntries({
      month: filterMonth.value,
      entryType: filterType.value || undefined,
      accountId: filterAccountId.value,
      categoryId: filterCategoryId.value,
      keyword: filterKeyword.value,
      page: filterPage.value,
      size: 50,
    })
  } catch (err) {
    message.error(err.message)
  } finally {
    loading.value = false
  }
}

async function refreshAll() {
  await Promise.all([loadMeta(), loadEntries()])
}

onMounted(refreshAll)

function openCreateEntry(defaultType = 'EXPENSE') {
  editingEntryId.value = null
  const form = defaultEntryForm()
  form.entryType = defaultType
  if (prioritizedAccounts.value.length > 0) {
    form.accountId = prioritizedAccounts.value[0].id
    if (prioritizedAccounts.value.length > 1) {
      form.toAccountId = prioritizedAccounts.value[1].id
    }
  }
  const cats = categories.value.filter((c) => c.active && c.direction === (defaultType === 'INCOME' ? 'INCOME' : 'EXPENSE'))
  if (cats.length > 0) form.categoryId = cats[0].id
  entryForm.value = form
  entryModalOpen.value = true
}

function openEditEntry(item) {
  editingEntryId.value = item.id
  entryForm.value = {
    entryType: item.entryType,
    amount: Number(item.amount),
    entryDate: item.entryDate,
    accountId: item.accountId,
    toAccountId: item.toAccountId,
    categoryId: item.categoryId,
    merchant: item.merchant || '',
    note: item.note || '',
    tags: item.tags || '',
    attachmentUrls: item.attachmentUrls || '',
  }
  entryModalOpen.value = true
}

function onEntryTypeChange(val) {
  entryForm.value.entryType = val
  if (val === 'TRANSFER') {
    entryForm.value.categoryId = null
  } else {
    const dir = val === 'INCOME' ? 'INCOME' : 'EXPENSE'
    const first = categories.value.find((c) => c.active && c.direction === dir)
    entryForm.value.categoryId = first ? first.id : null
  }
}

async function saveEntry() {
  if (!entryForm.value.amount || entryForm.value.amount <= 0) {
    message.warning('请输入大于 0 的金额')
    return
  }
  if (!entryForm.value.accountId) {
    message.warning('请先创建并选择账户')
    return
  }
  savingEntry.value = true
  try {
    const payload = { ...entryForm.value }
    if (editingEntryId.value) {
      await ledgerApi.updateEntry(editingEntryId.value, payload)
      message.success('已更新流水')
    } else {
      await ledgerApi.createEntry(payload)
      message.success('已记一笔')
    }
    entryModalOpen.value = false
    await refreshAll()
  } catch (err) {
    message.error(err.message)
  } finally {
    savingEntry.value = false
  }
}

async function removeEntry(id) {
  try {
    await ledgerApi.deleteEntry(id)
    message.success('已删除流水')
    await refreshAll()
  } catch (err) {
    message.error(err.message)
  }
}

async function handleReceiptUpload(event) {
  const file = event.target?.files?.[0]
  if (!file) return
  try {
    const uploaded = await api.uploadFile(file)
    const urls = entryForm.value.attachmentUrls
      ? entryForm.value.attachmentUrls.split(',').filter(Boolean)
      : []
    urls.push(uploaded.url)
    entryForm.value.attachmentUrls = urls.join(',')
    message.success('小票已上传')
  } catch (err) {
    message.error(err.message)
  } finally {
    event.target.value = ''
  }
}

// 账户管理
function openAccountModal() {
  editingAccountId.value = null
  accountForm.value = { name: '', accountType: 'EWALLET', initialBalance: 0, sortOrder: 0 }
  accountModalOpen.value = true
}

function editAccount(acc) {
  editingAccountId.value = acc.id
  accountForm.value = {
    name: acc.name,
    accountType: acc.accountType,
    initialBalance: Number(acc.initialBalance || 0),
    sortOrder: acc.sortOrder || 0,
  }
}

async function saveAccount() {
  if (!accountForm.value.name.trim()) {
    message.warning('请输入账户名称')
    return
  }
  try {
    if (editingAccountId.value) {
      await ledgerApi.updateAccount(editingAccountId.value, accountForm.value)
      message.success('账户已更新')
    } else {
      await ledgerApi.createAccount(accountForm.value)
      message.success('账户已创建')
    }
    editingAccountId.value = null
    accountForm.value = { name: '', accountType: 'EWALLET', initialBalance: 0, sortOrder: 0 }
    await refreshAll()
  } catch (err) {
    message.error(err.message)
  }
}

async function toggleAccActive(acc, active) {
  try {
    await ledgerApi.toggleAccountActive(acc.id, active)
    await refreshAll()
  } catch (err) {
    message.error(err.message)
  }
}

async function removeAccount(id) {
  try {
    await ledgerApi.deleteAccount(id)
    message.success('账户已删除')
    await refreshAll()
  } catch (err) {
    message.error(err.message)
  }
}

function filterByAccount(id) {
  filterAccountId.value = filterAccountId.value === id ? null : id
  filterPage.value = 1
  loadEntries()
}

function onDrillCategory({ month, categoryId }) {
  filterMonth.value = month
  filterType.value = 'EXPENSE'
  filterCategoryId.value = categoryId
  filterPage.value = 1
  viewMode.value = 'entries'
  loadEntries()
}

// 分类管理弹窗 (V3.8 Stage A)
const categoryModalOpen = ref(false)
const catModalDir = ref('EXPENSE')
const editingCatId = ref(null)
const catForm = ref({ name: '', icon: '🏷️', direction: 'EXPENSE' })

const filteredModalCategories = computed(() =>
  categories.value.filter((c) => c.direction === catModalDir.value)
)

function openCategoryModal() {
  editingCatId.value = null
  catForm.value = { name: '', icon: '🏷️', direction: catModalDir.value }
  categoryModalOpen.value = true
}

function editCategory(cat) {
  editingCatId.value = cat.id
  catModalDir.value = cat.direction
  catForm.value = { name: cat.name, icon: cat.icon || '🏷️', direction: cat.direction }
}

async function saveCategory() {
  if (!catForm.value.name.trim()) {
    message.warning('请输入分类名称')
    return
  }
  try {
    if (editingCatId.value) {
      await ledgerApi.updateCategory(editingCatId.value, {
        name: catForm.value.name.trim(),
        icon: catForm.value.icon.trim() || '🏷️',
      })
      message.success('分类已更新')
    } else {
      await ledgerApi.createCategory({
        name: catForm.value.name.trim(),
        icon: catForm.value.icon.trim() || '🏷️',
        direction: catModalDir.value,
      })
      message.success('分类已创建')
    }
    editingCatId.value = null
    catForm.value = { name: '', icon: '🏷️', direction: catModalDir.value }
    await refreshAll()
  } catch (err) {
    message.error(err.message)
  }
}

async function toggleCatActive(cat, active) {
  try {
    await ledgerApi.updateCategory(cat.id, { active })
    await refreshAll()
  } catch (err) {
    message.error(err.message)
  }
}

async function removeCategory(id) {
  try {
    await ledgerApi.deleteCategory(id)
    message.success('分类已删除')
    await refreshAll()
  } catch (err) {
    message.error(err.message)
  }
}
</script>

<template>
  <div class="ledger-wrap">
    <div style="display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px">
      <NTabs v-model:value="viewMode" type="segment" size="small" style="width: 240px">
        <NTab name="entries">流水明细</NTab>
        <NTab name="report">预算与报表</NTab>
      </NTabs>
    </div>

    <LedgerBudgetReportPanel v-if="viewMode === 'report'" @drill-category="onDrillCategory" />

    <template v-else>
    <!-- 顶部汇总条 -->
    <div class="ledger-summary-bar">
      <div class="ledger-kpis">
        <div class="ledger-kpi">
          <span class="kpi-label">本月收入</span>
          <span class="kpi-val income">+¥{{ formatMoney(entriesData.totalIncome) }}</span>
        </div>
        <div class="ledger-kpi">
          <span class="kpi-label">本月支出</span>
          <span class="kpi-val expense">-¥{{ formatMoney(entriesData.totalExpense) }}</span>
        </div>
        <div class="ledger-kpi">
          <span class="kpi-label">本月结余</span>
          <span class="kpi-val">¥{{ formatMoney(entriesData.balance) }}</span>
        </div>
        <div class="ledger-kpi">
          <span class="kpi-label">账户净总额</span>
          <span class="kpi-val">¥{{ formatMoney(totalBalance) }}</span>
        </div>
      </div>
      <div class="ledger-actions">
        <NButton size="small" @click="importModalOpen = true">导入微信账单</NButton>
        <NButton size="small" @click="openCategoryModal">分类管理</NButton>
        <NButton size="small" @click="openAccountModal">账户管理</NButton>
        <NButton type="primary" size="small" @click="openCreateEntry('EXPENSE')">+ 记一笔</NButton>
      </div>
    </div>

    <WechatImportModal
      v-model:show="importModalOpen"
      :accounts="accounts"
      :categories="categories"
      @imported="refreshAll"
    />

    <!-- 账户卡片条 -->
    <div v-if="accounts.length" class="account-strip">
      <div
        v-for="acc in activeAccounts"
        :key="acc.id"
        class="account-chip"
        :class="{ active: filterAccountId === acc.id }"
        @click="filterByAccount(acc.id)"
      >
        <div class="account-chip-top">
          <span class="account-name">{{ acc.name }}</span>
          <NTag size="tiny" :bordered="false">{{ accountTypeLabels[acc.accountType] || acc.accountType }}</NTag>
        </div>
        <div
          class="account-balance"
          :class="{ negative: acc.accountType === 'CREDIT' && Number(acc.currentBalance) < 0 }"
        >
          ¥{{ formatMoney(acc.currentBalance) }}
        </div>
      </div>
    </div>
    <NCard v-else size="small" class="empty-account-hint">
      还没有记账账户，点击右上角「账户管理」创建一个（如：微信零钱、招行储蓄卡）即可开始记账。
    </NCard>

    <!-- 筛选栏 -->
    <div class="ledger-filters">
      <NInput
        v-model:value="filterMonth"
        type="month"
        size="small"
        style="width: 145px"
        @update:value="() => { filterPage = 1; loadEntries() }"
      />
      <NSelect
        v-model:value="filterType"
        size="small"
        style="width: 110px"
        :options="[
          { label: '全部类型', value: '' },
          { label: '支出', value: 'EXPENSE' },
          { label: '收入', value: 'INCOME' },
          { label: '转账', value: 'TRANSFER' },
        ]"
        @update:value="() => { filterPage = 1; loadEntries() }"
      />
      <NSelect
        v-model:value="filterAccountId"
        size="small"
        style="width: 140px"
        :options="allAccountFilterOptions"
        @update:value="() => { filterPage = 1; loadEntries() }"
      />
      <NSelect
        v-model:value="filterCategoryId"
        size="small"
        style="width: 150px"
        :options="categoryFilterOptions"
        @update:value="() => { filterPage = 1; loadEntries() }"
      />
      <NInput
        v-model:value="filterKeyword"
        size="small"
        clearable
        placeholder="搜商户 / 备注 / 标签"
        style="width: 200px"
        @keyup.enter="() => { filterPage = 1; loadEntries() }"
      />
      <NButton size="small" @click="() => { filterPage = 1; loadEntries() }">筛选</NButton>
    </div>

    <!-- 按日分组流水列表 -->
    <div v-if="groupedEntries.length" class="ledger-groups">
      <div v-for="group in groupedEntries" :key="group.date" class="day-group">
        <div class="day-header">
          <span class="day-date">{{ group.date }}</span>
          <span class="day-totals">
            <span v-if="group.income > 0" class="income">收 +¥{{ formatMoney(group.income) }}</span>
            <span v-if="group.expense > 0" class="expense">支 -¥{{ formatMoney(group.expense) }}</span>
          </span>
        </div>
        <div class="day-rows">
          <div v-for="item in group.items" :key="item.id" class="entry-row">
            <div class="entry-left">
              <span class="entry-icon">
                {{ item.entryType === 'TRANSFER' ? '⇄' : (item.categoryIcon || '🏷️') }}
              </span>
              <div class="entry-main">
                <div class="entry-title">
                  <template v-if="item.entryType === 'TRANSFER'">
                    转账：{{ item.accountName }} → {{ item.toAccountName }}
                  </template>
                  <template v-else>
                    {{ item.categoryName || '未分类' }}
                    <span v-if="item.merchant" class="entry-merchant">· {{ item.merchant }}</span>
                  </template>
                </div>
                <div class="entry-sub">
                  <span>{{ item.accountName }}</span>
                  <span v-if="item.note">· {{ item.note }}</span>
                  <span v-if="item.tags" class="entry-tags">#{{ item.tags }}</span>
                </div>
              </div>
            </div>
            <div class="entry-right">
              <span
                class="entry-amount"
                :class="{
                  income: item.entryType === 'INCOME',
                  expense: item.entryType === 'EXPENSE',
                }"
              >
                {{ item.entryType === 'INCOME' ? '+' : item.entryType === 'EXPENSE' ? '-' : '' }}¥{{ formatMoney(item.amount) }}
              </span>
              <NButton text size="tiny" @click="openEditEntry(item)">编辑</NButton>
              <NPopconfirm @positive-click="removeEntry(item.id)">
                <template #trigger>
                  <NButton text size="tiny" type="error">删除</NButton>
                </template>
                确认删除这条流水吗？
              </NPopconfirm>
            </div>
          </div>
        </div>
      </div>

      <div v-if="entriesData.total > entriesData.size" class="pager-wrap">
        <NPagination
          v-model:page="filterPage"
          :page-size="entriesData.size"
          :item-count="entriesData.total"
          @update:page="loadEntries"
        />
      </div>
    </div>
    <NEmpty v-else description="本月暂无流水，点击「+ 记一笔」开始记录" style="margin: 36px 0" />
    </template>

    <!-- 记一笔 / 编辑流水弹窗 -->
    <NModal
      v-model:show="entryModalOpen"
      preset="card"
      :title="editingEntryId ? '编辑流水' : '记一笔'"
      style="width: 480px; max-width: 94vw"
    >
      <NTabs
        :value="entryForm.entryType"
        type="segment"
        size="small"
        style="margin-bottom: 14px"
        @update:value="onEntryTypeChange"
      >
        <NTab name="EXPENSE">支出</NTab>
        <NTab name="INCOME">收入</NTab>
        <NTab name="TRANSFER">转账</NTab>
      </NTabs>

      <div class="form-grid">
        <label class="form-field">
          <span>金额 *</span>
          <NInputNumber
            v-model:value="entryForm.amount"
            :min="0.01"
            :max="100000000"
            :precision="2"
            placeholder="0.00"
            style="width: 100%"
          />
        </label>

        <label class="form-field">
          <span>日期 *</span>
          <NInput v-model:value="entryForm.entryDate" type="date" />
        </label>

        <label class="form-field">
          <span>{{ entryForm.entryType === 'TRANSFER' ? '转出账户 *' : '账户 *' }}</span>
          <NSelect v-model:value="entryForm.accountId" :options="accountOptions" />
        </label>

        <label v-if="entryForm.entryType === 'TRANSFER'" class="form-field">
          <span>转入账户 *</span>
          <NSelect v-model:value="entryForm.toAccountId" :options="accountOptions" />
        </label>

        <label v-else class="form-field">
          <span>分类 *</span>
          <div class="cat-pills">
            <button
              v-for="cat in filteredCategoriesForForm"
              :key="cat.id"
              type="button"
              class="cat-pill"
              :class="{ selected: entryForm.categoryId === cat.id }"
              @click="entryForm.categoryId = cat.id"
            >
              <span>{{ cat.icon }}</span>
              <span>{{ cat.name }}</span>
            </button>
          </div>
        </label>

        <label v-if="entryForm.entryType !== 'TRANSFER'" class="form-field">
          <span>商户 / 对方</span>
          <NInput v-model:value="entryForm.merchant" placeholder="如：瑞幸咖啡、地铁" />
        </label>

        <label class="form-field">
          <span>备注</span>
          <NInput v-model:value="entryForm.note" placeholder="可选" />
        </label>

        <label class="form-field">
          <span>标签（逗号分隔）</span>
          <NInput v-model:value="entryForm.tags" placeholder="如：工作餐,报销" />
        </label>

        <div class="form-field">
          <span>小票附件</span>
          <div class="upload-row">
            <input type="file" accept="image/*,.pdf" @change="handleReceiptUpload" />
            <span v-if="entryForm.attachmentUrls" class="upload-ok">已附加小票</span>
          </div>
        </div>
      </div>

      <template #footer>
        <div style="display: flex; justify-content: flex-end; gap: 8px">
          <NButton @click="entryModalOpen = false">取消</NButton>
          <NButton type="primary" :loading="savingEntry" @click="saveEntry">保存</NButton>
        </div>
      </template>
    </NModal>

    <!-- 账户管理弹窗 -->
    <NModal
      v-model:show="accountModalOpen"
      preset="card"
      title="账户管理"
      style="width: 560px; max-width: 94vw"
    >
      <div class="acc-form">
        <NInput v-model:value="accountForm.name" placeholder="账户名称（如：微信零钱）" size="small" />
        <NSelect
          v-model:value="accountForm.accountType"
          size="small"
          style="width: 130px"
          :options="Object.entries(accountTypeLabels).map(([value, label]) => ({ value, label }))"
        />
        <NInputNumber
          v-model:value="accountForm.initialBalance"
          size="small"
          :precision="2"
          placeholder="初始余额"
          style="width: 130px"
        />
        <NButton type="primary" size="small" @click="saveAccount">
          {{ editingAccountId ? '保存' : '新增' }}
        </NButton>
      </div>

      <div class="acc-list">
        <div v-for="acc in accounts" :key="acc.id" class="acc-item">
          <div>
            <strong>{{ acc.name }}</strong>
            <NTag size="tiny" style="margin-left: 6px">{{ accountTypeLabels[acc.accountType] }}</NTag>
            <div class="acc-sub">
              初始 ¥{{ formatMoney(acc.initialBalance) }} · 当前 ¥{{ formatMoney(acc.currentBalance) }}
            </div>
          </div>
          <div class="acc-ops">
            <NSwitch
              :value="acc.active"
              size="small"
              @update:value="(v) => toggleAccActive(acc, v)"
            />
            <NButton text size="tiny" @click="editAccount(acc)">编辑</NButton>
            <NPopconfirm @positive-click="removeAccount(acc.id)">
              <template #trigger>
                <NButton text size="tiny" type="error">删除</NButton>
              </template>
              确认删除该账户吗？（有流水时无法删除）
            </NPopconfirm>
          </div>
        </div>
      </div>
    </NModal>

    <!-- 分类管理弹窗 (V3.8 Stage A) -->
    <NModal
      v-model:show="categoryModalOpen"
      preset="card"
      title="收支分类管理"
      style="width: 520px; max-width: 94vw"
    >
      <NTabs
        v-model:value="catModalDir"
        type="segment"
        size="small"
        style="width: 200px; margin-bottom: 12px"
        @update:value="() => { editingCatId = null; catForm = { name: '', icon: '🏷️', direction: catModalDir } }"
      >
        <NTab name="EXPENSE">支出分类</NTab>
        <NTab name="INCOME">收入分类</NTab>
      </NTabs>

      <div class="acc-form">
        <NInput v-model:value="catForm.icon" placeholder="图标" size="small" style="width: 72px" maxlength="6" />
        <NInput v-model:value="catForm.name" placeholder="分类名称（如：宠物、咖啡）" size="small" />
        <NButton type="primary" size="small" @click="saveCategory">
          {{ editingCatId ? '保存' : '新增' }}
        </NButton>
      </div>

      <div class="acc-list" style="max-height: 340px; overflow-y: auto">
        <div v-for="c in filteredModalCategories" :key="c.id" class="acc-item">
          <div style="display: flex; align-items: center; gap: 8px">
            <span style="font-size: 18px">{{ c.icon || '🏷️' }}</span>
            <strong>{{ c.name }}</strong>
            <NTag v-if="c.builtin" size="tiny" :bordered="false">内置</NTag>
          </div>
          <div class="acc-ops">
            <NSwitch :value="c.active" size="small" @update:value="(v) => toggleCatActive(c, v)" />
            <NButton text size="tiny" @click="editCategory(c)">编辑</NButton>
            <NPopconfirm v-if="!c.builtin" @positive-click="removeCategory(c.id)">
              <template #trigger>
                <NButton text size="tiny" type="error">删除</NButton>
              </template>
              确认删除该分类吗？（已有流水时无法删除）
            </NPopconfirm>
          </div>
        </div>
      </div>
    </NModal>
  </div>
</template>

<style scoped>
.ledger-wrap {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.ledger-summary-bar {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding: 12px 16px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border-color);
}
.ledger-kpis {
  display: flex;
  flex-wrap: wrap;
  gap: 20px;
}
.ledger-kpi {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.kpi-label {
  font-size: 12px;
  color: var(--text-secondary);
}
.kpi-val {
  font-size: 18px;
  font-weight: 700;
}
.income { color: #18a058; }
.expense { color: #d03050; }
.negative { color: #d03050; }
.ledger-actions {
  display: flex;
  gap: 8px;
}
.account-strip {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.account-chip {
  min-width: 138px;
  padding: 8px 12px;
  border-radius: 10px;
  background: var(--bg-card);
  border: 1px solid var(--border-color);
  cursor: pointer;
  transition: border-color 0.15s;
}
.account-chip.active {
  border-color: var(--primary-color, #2080f0);
}
.account-chip-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 6px;
  font-size: 12px;
}
.account-name {
  font-weight: 600;
}
.account-balance {
  margin-top: 4px;
  font-size: 15px;
  font-weight: 700;
}
.ledger-filters {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
}
.ledger-groups {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.day-group {
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border-color);
  overflow: hidden;
}
.day-header {
  display: flex;
  justify-content: space-between;
  padding: 8px 14px;
  font-size: 12px;
  color: var(--text-secondary);
  border-bottom: 1px solid var(--border-color);
}
.day-totals {
  display: flex;
  gap: 12px;
}
.day-rows {
  display: flex;
  flex-direction: column;
}
.entry-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 10px 14px;
  border-bottom: 1px solid var(--border-color);
}
.entry-row:last-child {
  border-bottom: none;
}
.entry-left {
  display: flex;
  align-items: center;
  gap: 10px;
}
.entry-icon {
  font-size: 18px;
  width: 28px;
  text-align: center;
}
.entry-title {
  font-size: 14px;
  font-weight: 500;
}
.entry-merchant {
  color: var(--text-secondary);
  font-weight: 400;
}
.entry-sub {
  font-size: 12px;
  color: var(--text-secondary);
  display: flex;
  gap: 6px;
}
.entry-right {
  display: flex;
  align-items: center;
  gap: 10px;
}
.entry-amount {
  font-weight: 700;
  font-size: 15px;
}
.pager-wrap {
  display: flex;
  justify-content: center;
  margin-top: 8px;
}
.form-grid {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.form-field {
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 12px;
  color: var(--text-secondary);
}
.cat-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.cat-pill {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px 10px;
  border-radius: 16px;
  border: 1px solid var(--border-color);
  background: transparent;
  color: inherit;
  cursor: pointer;
  font-size: 12px;
}
.cat-pill.selected {
  border-color: var(--primary-color, #2080f0);
  font-weight: 600;
}
.acc-form {
  display: flex;
  gap: 6px;
  margin-bottom: 12px;
}
.acc-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 320px;
  overflow-y: auto;
}
.acc-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 8px 10px;
  border: 1px solid var(--border-color);
  border-radius: 8px;
}
.acc-sub {
  font-size: 12px;
  color: var(--text-secondary);
}
.acc-ops {
  display: flex;
  align-items: center;
  gap: 8px;
}
.upload-row {
  display: flex;
  align-items: center;
  gap: 8px;
}
.upload-ok {
  color: #18a058;
  font-size: 12px;
}
</style>
