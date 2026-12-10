<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import {
  NButton,
  NCard,
  NCheckbox,
  NEmpty,
  NInput,
  NInputNumber,
  NModal,
  NSelect,
  NSwitch,
  NTag,
  useMessage,
} from 'naive-ui'
import { adminApi } from '../../api/admin'

const props = defineProps({
  page: { type: String, required: true },
  // 'health-records' | 'health-standards' | 'ledger-categories' | 'habit-templates' | 'rules' | 'rule-logs'
})

const message = useMessage()
const loading = ref(false)

// ==================== 1. 健康记录（全体用户） ====================
const healthRecords = ref([])
const hrKeyword = ref('')
const hrStartDate = ref('')
const hrEndDate = ref('')
const selectedHrIds = ref([])

async function loadHealthRecords() {
  loading.value = true
  try {
    healthRecords.value = await adminApi.listHealthRecords({
      keyword: hrKeyword.value,
      startDate: hrStartDate.value,
      endDate: hrEndDate.value,
    })
    selectedHrIds.value = []
  } catch (err) {
    message.error(err.message)
  } finally {
    loading.value = false
  }
}

function toggleHrCheck(id, checked) {
  if (checked) {
    if (!selectedHrIds.value.includes(id)) selectedHrIds.value.push(id)
  } else {
    selectedHrIds.value = selectedHrIds.value.filter((x) => x !== id)
  }
}

async function deleteOneHr(id) {
  try {
    await adminApi.deleteHealthRecord(id)
    message.success('健康记录已删除')
    await loadHealthRecords()
  } catch (err) {
    message.error(err.message)
  }
}

async function batchDeleteHr() {
  if (!selectedHrIds.value.length) return
  try {
    await adminApi.batchDeleteHealthRecords(selectedHrIds.value)
    message.success(`已批量删除 ${selectedHrIds.value.length} 条记录`)
    await loadHealthRecords()
  } catch (err) {
    message.error(err.message)
  }
}

// ==================== 2. 健康标准配置 ====================
const standards = ref([])
const stdKeyword = ref('')
const showStdModal = ref(false)
const editingStd = ref(null)
const stdForm = ref({ name: '', targetValue: 0, unit: '' })

const filteredStandards = computed(() => {
  const kw = stdKeyword.value.trim().toLowerCase()
  if (!kw) return standards.value
  return standards.value.filter(
    (s) => s.name.toLowerCase().includes(kw) || s.standardKey.toLowerCase().includes(kw)
  )
})

async function loadStandards() {
  loading.value = true
  try {
    standards.value = await adminApi.listHealthStandards()
  } catch (err) {
    message.error(err.message)
  } finally {
    loading.value = false
  }
}

function openEditStd(s) {
  editingStd.value = s
  stdForm.value = { name: s.name, targetValue: s.targetValue, unit: s.unit || '' }
  showStdModal.value = true
}

async function saveStd() {
  if (!editingStd.value) return
  try {
    await adminApi.updateHealthStandard(editingStd.value.standardKey, stdForm.value)
    message.success('健康标准已更新')
    showStdModal.value = false
    await loadStandards()
  } catch (err) {
    message.error(err.message)
  }
}

// ==================== 3. 收支分类 ====================
const categories = ref([])
const catKeyword = ref('')
const catDirection = ref('ALL')
const selectedCatIds = ref([])
const showCatModal = ref(false)
const editingCatId = ref(null)
const catForm = ref({ name: '', direction: 'EXPENSE', icon: '🏷️', active: true })

async function loadCategories() {
  loading.value = true
  try {
    categories.value = await adminApi.listLedgerCategories({
      keyword: catKeyword.value,
      direction: catDirection.value,
    })
    selectedCatIds.value = []
  } catch (err) {
    message.error(err.message)
  } finally {
    loading.value = false
  }
}

function toggleCatCheck(id, checked) {
  if (checked) {
    if (!selectedCatIds.value.includes(id)) selectedCatIds.value.push(id)
  } else {
    selectedCatIds.value = selectedCatIds.value.filter((x) => x !== id)
  }
}

function openCreateCat() {
  editingCatId.value = null
  catForm.value = { name: '', direction: 'EXPENSE', icon: '🏷️', active: true }
  showCatModal.value = true
}

function openEditCat(c) {
  editingCatId.value = c.id
  catForm.value = { name: c.name, direction: c.direction || 'EXPENSE', icon: c.icon || '🏷️', active: c.active !== false }
  showCatModal.value = true
}

async function saveCat() {
  try {
    if (editingCatId.value) {
      await adminApi.updateLedgerCategory(editingCatId.value, catForm.value)
      message.success('收支分类已更新')
    } else {
      await adminApi.createLedgerCategory(catForm.value)
      message.success('收支分类已新增')
    }
    showCatModal.value = false
    await loadCategories()
  } catch (err) {
    message.error(err.message)
  }
}

async function deleteCats(ids) {
  if (!ids.length) return
  try {
    await adminApi.batchDeleteLedgerCategories(ids)
    message.success('已删除所选分类')
    await loadCategories()
  } catch (err) {
    message.error(err.message)
  }
}

// ==================== 4. 习惯模板 ====================
const templates = ref([])
const tplKeyword = ref('')
const showTplModal = ref(false)
const editingTplId = ref(null)
const tplForm = ref({ name: '', tag: '健康', description: '', icon: '⭐', recommendedFreq: '每日', sortOrder: 0, enabled: true })

async function loadTemplates() {
  loading.value = true
  try {
    templates.value = await adminApi.listHabitTemplates(tplKeyword.value)
  } catch (err) {
    message.error(err.message)
  } finally {
    loading.value = false
  }
}

function openCreateTpl() {
  editingTplId.value = null
  tplForm.value = { name: '', tag: '健康', description: '', icon: '⭐', recommendedFreq: '每日', sortOrder: templates.value.length + 1, enabled: true }
  showTplModal.value = true
}

function openEditTpl(t) {
  editingTplId.value = t.id
  tplForm.value = {
    name: t.name,
    tag: t.tag || '健康',
    description: t.description || '',
    icon: t.icon || '⭐',
    recommendedFreq: t.recommendedFreq || '每日',
    sortOrder: t.sortOrder || 0,
    enabled: !!t.enabled,
  }
  showTplModal.value = true
}

async function saveTpl() {
  try {
    if (editingTplId.value) {
      await adminApi.updateHabitTemplate(editingTplId.value, tplForm.value)
      message.success('习惯模板已更新')
    } else {
      await adminApi.createHabitTemplate(tplForm.value)
      message.success('习惯模板已创建')
    }
    showTplModal.value = false
    await loadTemplates()
  } catch (err) {
    message.error(err.message)
  }
}

async function removeTpl(id) {
  try {
    await adminApi.deleteHabitTemplate(id)
    message.success('习惯模板已删除')
    await loadTemplates()
  } catch (err) {
    message.error(err.message)
  }
}

// ==================== 5. 联动规则 & 6. 规则执行日志 ====================
const rules = ref([])
const ruleLogs = ref([])
const ruleKeyword = ref('')
const ruleEnabledFilter = ref('ALL')
const patrolling = ref(false)
const showRuleModal = ref(false)
const editingRule = ref(null)
const ruleForm = ref({ enabled: true, thresholdValue: null, daysWindow: null, description: '' })

const filteredRules = computed(() =>
  rules.value.filter((r) => {
    const kw = ruleKeyword.value.trim().toLowerCase()
    const matchKw = !kw || r.ruleName.toLowerCase().includes(kw) || (r.description || '').toLowerCase().includes(kw)
    const matchEnabled =
      ruleEnabledFilter.value === 'ALL' ||
      (ruleEnabledFilter.value === 'ENABLED' && r.enabled) ||
      (ruleEnabledFilter.value === 'DISABLED' && !r.enabled)
    return matchKw && matchEnabled
  })
)

async function loadRules() {
  loading.value = true
  try {
    rules.value = await adminApi.listRules()
  } catch (err) {
    message.error(err.message)
  } finally {
    loading.value = false
  }
}

async function loadRuleLogs() {
  loading.value = true
  try {
    ruleLogs.value = await adminApi.listRuleLogs()
  } catch (err) {
    message.error(err.message)
  } finally {
    loading.value = false
  }
}

function openEditRule(r) {
  editingRule.value = r
  ruleForm.value = {
    enabled: !!r.enabled,
    thresholdValue: r.thresholdValue ?? null,
    daysWindow: r.daysWindow ?? null,
    description: r.description || '',
  }
  showRuleModal.value = true
}

async function saveRule() {
  if (!editingRule.value) return
  try {
    await adminApi.updateRule(editingRule.value.ruleKey, ruleForm.value)
    message.success('联动规则已更新')
    showRuleModal.value = false
    await loadRules()
  } catch (err) {
    message.error(err.message)
  }
}

async function quickToggleRule(r, enabled) {
  try {
    await adminApi.updateRule(r.ruleKey, { enabled })
    r.enabled = enabled
    message.success(`${r.ruleName} 已${enabled ? '启用' : '停用'}`)
  } catch (err) {
    message.error(err.message)
    await loadRules()
  }
}

async function triggerPatrol() {
  patrolling.value = true
  try {
    const alerts = await adminApi.runPatrol()
    message.success(`联动巡检完成，当前命中 ${alerts?.length || 0} 条提醒`)
    if (props.page === 'rule-logs') await loadRuleLogs()
  } catch (err) {
    message.error(err.message)
  } finally {
    patrolling.value = false
  }
}

function fmtTime(iso) {
  if (!iso) return '-'
  return String(iso).replace('T', ' ').slice(0, 19)
}

function starString(n) {
  if (!n) return '--'
  return '★'.repeat(Math.min(5, Math.max(0, n))) + '☆'.repeat(Math.max(0, 5 - n))
}

async function loadCurrent() {
  if (props.page === 'health-records') await loadHealthRecords()
  else if (props.page === 'health-standards') await loadStandards()
  else if (props.page === 'ledger-categories') await loadCategories()
  else if (props.page === 'habit-templates') await loadTemplates()
  else if (props.page === 'rules') await loadRules()
  else if (props.page === 'rule-logs') await loadRuleLogs()
}

watch(() => props.page, loadCurrent)
onMounted(loadCurrent)
</script>

<template>
  <!-- 1. 健康记录（全体用户） -->
  <NCard v-if="page === 'health-records'" :bordered="true" content-style="padding: 20px;">
    <div class="admin-toolbar">
      <h3 class="admin-page-title">健康记录</h3>
      <div class="admin-toolbar-right">
        <NInput
          v-model:value="hrKeyword"
          size="small"
          placeholder="搜索账号或饮食记录..."
          style="width: 190px"
          clearable
          @keyup.enter="loadHealthRecords"
        />
        <input v-model="hrStartDate" type="date" class="admin-date-input" />
        <span class="muted">-</span>
        <input v-model="hrEndDate" type="date" class="admin-date-input" />
        <NButton size="small" @click="loadHealthRecords">查询</NButton>
        <NButton size="small" type="error" secondary :disabled="selectedHrIds.length === 0" @click="batchDeleteHr">
          批量删除 ({{ selectedHrIds.length }})
        </NButton>
      </div>
    </div>

    <div class="admin-table-wrap">
      <table class="admin-table">
        <thead>
          <tr>
            <th style="width: 36px"></th>
            <th>账号</th>
            <th>记录日期</th>
            <th>步数</th>
            <th>睡眠时长</th>
            <th>睡眠质量</th>
            <th>饮食内容</th>
            <th>体重</th>
            <th>饮水量</th>
            <th style="text-align: right">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="r in healthRecords" :key="r.id">
            <td>
              <NCheckbox
                :checked="selectedHrIds.includes(r.id)"
                @update:checked="(v) => toggleHrCheck(r.id, v)"
              />
            </td>
            <td><strong>{{ r.username }}</strong></td>
            <td class="tnum">{{ r.logDate }}</td>
            <td class="tnum">{{ r.steps != null ? r.steps : '--' }}</td>
            <td class="tnum">{{ r.sleepHours != null ? `${r.sleepHours}h` : '--' }}</td>
            <td style="color: #f59e0b; letter-spacing: 1px">{{ starString(r.sleepQuality) }}</td>
            <td class="muted" style="max-width: 220px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap">
              {{ r.dietNote || '--' }}
            </td>
            <td class="tnum">{{ r.weightKg != null ? `${r.weightKg}kg` : '--' }}</td>
            <td class="tnum">{{ r.waterMl != null ? `${r.waterMl}ml` : '--' }}</td>
            <td style="text-align: right">
              <NButton size="tiny" quaternary type="error" @click="deleteOneHr(r.id)">删除</NButton>
            </td>
          </tr>
        </tbody>
      </table>
      <NEmpty v-if="!loading && healthRecords.length === 0" description="暂无用户日常健康记录" style="padding: 36px 0" />
    </div>
  </NCard>

  <!-- 2. 健康标准配置 -->
  <NCard v-else-if="page === 'health-standards'" :bordered="true" content-style="padding: 20px;">
    <div class="admin-toolbar">
      <h3 class="admin-page-title">健康标准配置</h3>
      <div class="admin-toolbar-right">
        <NInput v-model:value="stdKeyword" size="small" placeholder="搜索标准..." style="width: 210px" clearable />
      </div>
    </div>

    <div class="admin-table-wrap">
      <table class="admin-table">
        <thead>
          <tr>
            <th>标准名称</th>
            <th>标准键</th>
            <th>标准值</th>
            <th>单位</th>
            <th>最近更新</th>
            <th style="text-align: right">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="s in filteredStandards" :key="s.standardKey">
            <td><strong>{{ s.name }}</strong></td>
            <td style="font-family: monospace; font-size: 12.5px" class="muted">{{ s.standardKey }}</td>
            <td class="tnum" style="font-weight: 600; color: #2563eb">{{ s.targetValue }}</td>
            <td>{{ s.unit || '-' }}</td>
            <td class="tnum muted">{{ fmtTime(s.updatedAt) }}</td>
            <td style="text-align: right">
              <NButton size="tiny" quaternary type="info" @click="openEditStd(s)">修改</NButton>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <NModal v-model:show="showStdModal" preset="card" title="修改健康标准" style="width: 420px">
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div>
          <label class="field-label">标准名称</label>
          <NInput v-model:value="stdForm.name" />
        </div>
        <div class="grid-2" style="gap: 10px">
          <div>
            <label class="field-label">参考标准值 *</label>
            <NInputNumber v-model:value="stdForm.targetValue" :min="0.1" style="width: 100%" />
          </div>
          <div>
            <label class="field-label">单位</label>
            <NInput v-model:value="stdForm.unit" />
          </div>
        </div>
        <div class="flex-row" style="justify-content: flex-end; gap: 8px">
          <NButton @click="showStdModal = false">取消</NButton>
          <NButton type="info" @click="saveStd">保存修改</NButton>
        </div>
      </div>
    </NModal>
  </NCard>

  <!-- 3. 收支分类 -->
  <NCard v-else-if="page === 'ledger-categories'" :bordered="true" content-style="padding: 20px;">
    <div class="admin-toolbar">
      <h3 class="admin-page-title">收支分类</h3>
      <div class="admin-toolbar-right">
        <NInput
          v-model:value="catKeyword"
          size="small"
          placeholder="搜索分类..."
          style="width: 180px"
          clearable
          @keyup.enter="loadCategories"
        />
        <NSelect
          v-model:value="catDirection"
          size="small"
          style="width: 120px"
          :options="[
            { value: 'ALL', label: '全部方向' },
            { value: 'INCOME', label: '收入' },
            { value: 'EXPENSE', label: '支出' },
          ]"
          @update:value="loadCategories"
        />
        <NButton size="small" @click="loadCategories">查询</NButton>
        <NButton size="small" type="info" @click="openCreateCat">+ 新增分类</NButton>
        <NButton
          size="small"
          type="error"
          secondary
          :disabled="selectedCatIds.length === 0"
          @click="deleteCats(selectedCatIds)"
        >
          批量删除 ({{ selectedCatIds.length }})
        </NButton>
      </div>
    </div>

    <div class="admin-table-wrap">
      <table class="admin-table">
        <thead>
          <tr>
            <th style="width: 36px"></th>
            <th>分类名称</th>
            <th>分类图标</th>
            <th>收支方向</th>
            <th>状态</th>
            <th style="text-align: right">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="c in categories" :key="c.id">
            <td>
              <NCheckbox
                :checked="selectedCatIds.includes(c.id)"
                @update:checked="(v) => toggleCatCheck(c.id, v)"
              />
            </td>
            <td><strong>{{ c.name }}</strong></td>
            <td style="font-size: 18px">{{ c.icon || '🏷️' }}</td>
            <td>
              <NTag size="small" :type="c.direction === 'INCOME' ? 'success' : 'info'" :bordered="false">
                {{ c.direction === 'INCOME' ? '收入' : '支出' }}
              </NTag>
            </td>
            <td>
              <NTag size="small" :type="c.active !== false ? 'success' : 'default'" :bordered="false">
                {{ c.active !== false ? '启用' : '停用' }}
              </NTag>
            </td>
            <td style="text-align: right; white-space: nowrap">
              <NButton size="tiny" quaternary type="info" @click="openEditCat(c)">修改</NButton>
              <NButton size="tiny" quaternary type="error" @click="deleteCats([c.id])">删除</NButton>
            </td>
          </tr>
        </tbody>
      </table>
      <NEmpty v-if="!loading && categories.length === 0" description="暂无收支分类" style="padding: 36px 0" />
    </div>

    <NModal v-model:show="showCatModal" preset="card" :title="editingCatId ? '修改收支分类' : '新增收支分类'" style="width: 420px">
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div>
          <label class="field-label">分类名称 *</label>
          <NInput v-model:value="catForm.name" placeholder="例如：餐饮 / 工资 / 理财收益" />
        </div>
        <div class="grid-2" style="gap: 10px">
          <div>
            <label class="field-label">收支方向</label>
            <NSelect
              v-model:value="catForm.direction"
              :options="[
                { value: 'EXPENSE', label: '支出' },
                { value: 'INCOME', label: '收入' },
              ]"
            />
          </div>
          <div>
            <label class="field-label">图标 Emoji</label>
            <NInput v-model:value="catForm.icon" placeholder="🍽️" />
          </div>
        </div>
        <div class="flex-row" style="gap: 8px">
          <NSwitch v-model:value="catForm.active" />
          <span style="font-size: 13px">启用该分类</span>
        </div>
        <div class="flex-row" style="justify-content: flex-end; gap: 8px">
          <NButton @click="showCatModal = false">取消</NButton>
          <NButton type="info" @click="saveCat">保存</NButton>
        </div>
      </div>
    </NModal>
  </NCard>

  <!-- 4. 习惯模板 -->
  <NCard v-else-if="page === 'habit-templates'" :bordered="true" content-style="padding: 20px;">
    <div class="admin-toolbar">
      <h3 class="admin-page-title">习惯模板</h3>
      <div class="admin-toolbar-right">
        <NInput
          v-model:value="tplKeyword"
          size="small"
          placeholder="搜索模板名称或分类..."
          style="width: 200px"
          clearable
          @keyup.enter="loadTemplates"
        />
        <NButton size="small" @click="loadTemplates">查询</NButton>
        <NButton size="small" type="info" @click="openCreateTpl">+ 新增习惯模板</NButton>
      </div>
    </div>

    <div class="admin-table-wrap">
      <table class="admin-table">
        <thead>
          <tr>
            <th>图标</th>
            <th>模板名称</th>
            <th>分类标签</th>
            <th>推荐频率</th>
            <th>说明</th>
            <th>排序</th>
            <th>状态</th>
            <th style="text-align: right">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="t in templates" :key="t.id">
            <td style="font-size: 18px">{{ t.icon || '⭐' }}</td>
            <td><strong>{{ t.name }}</strong></td>
            <td><NTag size="small" type="info" :bordered="false">{{ t.tag }}</NTag></td>
            <td class="muted">{{ t.recommendedFreq }}</td>
            <td class="muted" style="max-width: 260px">{{ t.description || '-' }}</td>
            <td class="tnum">{{ t.sortOrder }}</td>
            <td>
              <NTag size="small" :type="t.enabled ? 'success' : 'default'" :bordered="false">
                {{ t.enabled ? '已上架' : '已下架' }}
              </NTag>
            </td>
            <td style="text-align: right; white-space: nowrap">
              <NButton size="tiny" quaternary type="info" @click="openEditTpl(t)">修改</NButton>
              <NButton size="tiny" quaternary type="error" @click="removeTpl(t.id)">删除</NButton>
            </td>
          </tr>
        </tbody>
      </table>
      <NEmpty v-if="!loading && templates.length === 0" description="暂无习惯模板" style="padding: 36px 0" />
    </div>

    <NModal v-model:show="showTplModal" preset="card" :title="editingTplId ? '编辑习惯模板' : '新增习惯模板'" style="width: 460px">
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div class="grid-2" style="gap: 10px">
          <div>
            <label class="field-label">模板名称 *</label>
            <NInput v-model:value="tplForm.name" placeholder="例如：每日阅读 30 分钟" />
          </div>
          <div>
            <label class="field-label">分类标签</label>
            <NInput v-model:value="tplForm.tag" placeholder="健康 / 成长 / 作息" />
          </div>
        </div>
        <div class="grid-3" style="gap: 10px">
          <div>
            <label class="field-label">图标</label>
            <NInput v-model:value="tplForm.icon" placeholder="📚" />
          </div>
          <div>
            <label class="field-label">推荐频率</label>
            <NInput v-model:value="tplForm.recommendedFreq" placeholder="每日" />
          </div>
          <div>
            <label class="field-label">排序值</label>
            <NInputNumber v-model:value="tplForm.sortOrder" :min="0" style="width: 100%" />
          </div>
        </div>
        <div>
          <label class="field-label">模板描述</label>
          <NInput v-model:value="tplForm.description" type="textarea" :rows="2" placeholder="介绍该习惯带来的好处..." />
        </div>
        <div class="flex-row" style="gap: 8px">
          <NSwitch v-model:value="tplForm.enabled" />
          <span style="font-size: 13px">在个人端模板库展示</span>
        </div>
        <div class="flex-row" style="justify-content: flex-end; gap: 8px">
          <NButton @click="showTplModal = false">取消</NButton>
          <NButton type="info" @click="saveTpl">保存</NButton>
        </div>
      </div>
    </NModal>
  </NCard>

  <!-- 5. 联动规则 -->
  <NCard v-else-if="page === 'rules'" :bordered="true" content-style="padding: 20px;">
    <div class="admin-toolbar">
      <h3 class="admin-page-title">联动规则</h3>
      <div class="admin-toolbar-right">
        <NInput v-model:value="ruleKeyword" size="small" placeholder="搜索规则..." style="width: 200px" clearable />
        <NSelect
          v-model:value="ruleEnabledFilter"
          size="small"
          style="width: 120px"
          :options="[
            { value: 'ALL', label: '启用状态' },
            { value: 'ENABLED', label: '已启用' },
            { value: 'DISABLED', label: '已停用' },
          ]"
        />
        <NButton size="small" type="info" :loading="patrolling" @click="triggerPatrol">立即执行巡检</NButton>
      </div>
    </div>

    <div class="admin-table-wrap">
      <table class="admin-table">
        <thead>
          <tr>
            <th>规则名称</th>
            <th>所属领域</th>
            <th>条件阈值</th>
            <th>持续/提前天数</th>
            <th>提醒说明</th>
            <th>是否启用</th>
            <th style="text-align: right">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="r in filteredRules" :key="r.ruleKey">
            <td><strong>{{ r.ruleName }}</strong></td>
            <td><NTag size="small" :bordered="false">{{ r.category }}</NTag></td>
            <td class="tnum">{{ r.thresholdValue != null ? `${r.thresholdValue}${r.unit || ''}` : '-' }}</td>
            <td class="tnum">{{ r.daysWindow != null ? `${r.daysWindow} 天` : '-' }}</td>
            <td class="muted" style="max-width: 280px">{{ r.description }}</td>
            <td>
              <NSwitch :value="r.enabled" size="small" @update:value="(v) => quickToggleRule(r, v)" />
            </td>
            <td style="text-align: right">
              <NButton size="tiny" quaternary type="info" @click="openEditRule(r)">修改</NButton>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <NModal v-model:show="showRuleModal" preset="card" :title="`编辑联动规则：${editingRule?.ruleName || ''}`" style="width: 460px">
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div class="flex-row" style="gap: 8px">
          <NSwitch v-model:value="ruleForm.enabled" />
          <span style="font-size: 13px">启用该联动规则</span>
        </div>
        <div class="grid-2" style="gap: 10px">
          <div>
            <label class="field-label">条件阈值 {{ editingRule?.unit ? `(${editingRule.unit})` : '' }}</label>
            <NInputNumber v-model:value="ruleForm.thresholdValue" style="width: 100%" placeholder="可选" />
          </div>
          <div>
            <label class="field-label">持续 / 提前窗口（天）</label>
            <NInputNumber v-model:value="ruleForm.daysWindow" :min="1" style="width: 100%" placeholder="可选" />
          </div>
        </div>
        <div>
          <label class="field-label">规则说明</label>
          <NInput v-model:value="ruleForm.description" type="textarea" :rows="2" />
        </div>
        <div class="flex-row" style="justify-content: flex-end; gap: 8px">
          <NButton @click="showRuleModal = false">取消</NButton>
          <NButton type="info" @click="saveRule">保存</NButton>
        </div>
      </div>
    </NModal>
  </NCard>

  <!-- 6. 规则执行日志 -->
  <NCard v-else :bordered="true" content-style="padding: 20px;">
    <div class="admin-toolbar">
      <h3 class="admin-page-title">规则执行日志</h3>
      <div class="admin-toolbar-right">
        <NButton size="small" type="info" :loading="patrolling" @click="triggerPatrol">手动巡检一次</NButton>
        <NButton size="small" @click="loadRuleLogs">刷新日志</NButton>
      </div>
    </div>

    <div class="admin-table-wrap">
      <table class="admin-table">
        <thead>
          <tr>
            <th>执行时间</th>
            <th>触发方式</th>
            <th>巡检规则数</th>
            <th>命中提醒数</th>
            <th>巡检摘要</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="l in ruleLogs" :key="l.id">
            <td class="tnum muted" style="white-space: nowrap">{{ fmtTime(l.executedAt) }}</td>
            <td>
              <NTag size="small" :type="l.triggerSource === 'SCHEDULED' ? 'info' : 'success'" :bordered="false">
                {{ l.triggerSource === 'SCHEDULED' ? '定时任务' : '手动触发' }}
              </NTag>
            </td>
            <td class="tnum">{{ l.rulesChecked }}</td>
            <td class="tnum"><strong>{{ l.activeAlerts }}</strong></td>
            <td class="muted">{{ l.summary || '-' }}</td>
          </tr>
        </tbody>
      </table>
      <NEmpty v-if="!loading && ruleLogs.length === 0" description="暂无规则执行日志，可点击右上角「手动巡检一次」" style="padding: 36px 0" />
    </div>
  </NCard>
</template>
