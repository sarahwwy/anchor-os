<script setup>
import { computed, ref, watch } from 'vue'
import { NButton, NCheckbox, NModal, NSelect, NTag, useMessage } from 'naive-ui'
import { ledgerApi } from '../api/ledger'

const props = defineProps({
  show: { type: Boolean, default: false },
  accounts: { type: Array, default: () => [] },
  categories: { type: Array, default: () => [] },
})

const emit = defineEmits(['update:show', 'imported'])
const message = useMessage()

const step = ref('upload') // upload | preview | done
const accountId = ref(null)
const uploading = ref(false)
const committing = ref(false)
const preview = ref(null)
const rows = ref([])
const commitResult = ref(null)

watch(
  () => props.show,
  (v) => {
    if (v) {
      step.value = 'upload'
      preview.value = null
      rows.value = []
      commitResult.value = null
      const active = props.accounts.filter((a) => a.active)
      const wx = active.find((a) => a.name.includes('微信'))
      accountId.value = wx ? wx.id : active[0]?.id || null
    }
  }
)

const accountOptions = computed(() =>
  props.accounts.filter((a) => a.active).map((a) => ({ label: a.name, value: a.id }))
)

function catOptionsFor(dir) {
  return props.categories
    .filter((c) => c.active && c.direction === (dir || 'EXPENSE'))
    .map((c) => ({ label: `${c.icon || ''} ${c.name}`, value: c.id }))
}

async function onFileChange(e) {
  const file = e.target?.files?.[0]
  if (!file) return
  uploading.value = true
  try {
    const data = await ledgerApi.previewWechat(file)
    preview.value = data
    rows.value = (data.rows || []).map((r) => ({
      ...r,
      include: r.status === 'IMPORTABLE',
      entryType: r.entryType || 'EXPENSE',
      categoryId: r.suggestedCategoryId,
      rememberRule: false,
    }))
    step.value = 'preview'
  } catch (err) {
    message.error(err.message)
  } finally {
    uploading.value = false
    e.target.value = ''
  }
}

async function doCommit() {
  if (!accountId.value) {
    message.warning('请选择入账账户')
    return
  }
  committing.value = true
  try {
    commitResult.value = await ledgerApi.commitWechat({
      batchToken: preview.value.batchToken,
      accountId: accountId.value,
      rows: rows.value.map((r) => ({
        rowNo: r.rowNo,
        include: r.include,
        entryType: r.entryType,
        categoryId: r.categoryId,
        rememberRule: r.rememberRule,
        ruleKeyword: r.merchant,
      })),
    })
    step.value = 'done'
    message.success(`成功导入 ${commitResult.value.importedCount} 笔`)
    emit('imported')
  } catch (err) {
    message.error(err.message)
  } finally {
    committing.value = false
  }
}

async function doRollback() {
  if (!commitResult.value?.batchNo) return
  try {
    const res = await ledgerApi.rollbackBatch(commitResult.value.batchNo)
    message.success(`已撤销批次 ${res.batchNo}，删除 ${res.deletedCount} 笔`)
    emit('imported')
    emit('update:show', false)
  } catch (err) {
    message.error(err.message)
  }
}
</script>

<template>
  <NModal
    :show="show"
    preset="card"
    title="导入微信账单 CSV"
    style="width: 820px; max-width: 96vw"
    @update:show="(v) => emit('update:show', v)"
  >
    <div v-if="step === 'upload'" style="display: flex; flex-direction: column; gap: 12px">
      <div style="font-size: 13px; color: var(--text-secondary)">
        支持微信支付导出的 CSV 账单（UTF-8 / GBK 自动识别，文件仅在内存解析，不落盘保存）。
      </div>
      <label style="font-size: 12px">
        入账账户：
        <NSelect v-model:value="accountId" :options="accountOptions" style="margin-top: 4px" />
      </label>
      <div>
        <input type="file" accept=".csv,text/csv" :disabled="uploading" @change="onFileChange" />
        <span v-if="uploading" style="margin-left: 8px; font-size: 12px">正在解析...</span>
      </div>
    </div>

    <div v-else-if="step === 'preview' && preview" style="display: flex; flex-direction: column; gap: 10px">
      <div style="display: flex; flex-wrap: wrap; gap: 8px; align-items: center; justify-content: space-between">
        <div style="display: flex; gap: 6px; flex-wrap: wrap">
          <NTag size="small">总计 {{ preview.total }}</NTag>
          <NTag size="small" type="success">可导入 {{ preview.importable }}</NTag>
          <NTag size="small" type="warning">重复 {{ preview.duplicates }}</NTag>
          <NTag size="small">跳过 {{ preview.skipped }}</NTag>
          <NTag size="small" type="error">失败 {{ preview.failed }}</NTag>
        </div>
        <NSelect v-model:value="accountId" :options="accountOptions" size="small" style="width: 180px" />
      </div>

      <div class="preview-table">
        <div v-for="r in rows" :key="r.rowNo" class="preview-row">
          <NCheckbox
            v-model:checked="r.include"
            :disabled="r.status === 'DUPLICATE' || r.status === 'FAILED'"
          />
          <span class="col-date">{{ r.date || '-' }}</span>
          <span class="col-merchant" :title="r.note">{{ r.merchant || r.note || '-' }}</span>
          <span class="col-amt">¥{{ r.amount }}</span>
          <NSelect
            v-model:value="r.entryType"
            size="tiny"
            style="width: 78px"
            :disabled="r.status === 'DUPLICATE' || r.status === 'FAILED'"
            :options="[{ label: '支出', value: 'EXPENSE' }, { label: '收入', value: 'INCOME' }]"
          />
          <NSelect
            v-model:value="r.categoryId"
            size="tiny"
            style="width: 120px"
            :disabled="r.status === 'DUPLICATE' || r.status === 'FAILED'"
            :options="catOptionsFor(r.entryType)"
          />
          <NCheckbox v-model:checked="r.rememberRule" :disabled="!r.merchant || !r.include">记规则</NCheckbox>
          <span class="col-reason">{{ r.reason }}</span>
        </div>
      </div>

      <div style="display: flex; justify-content: flex-end; gap: 8px">
        <NButton @click="step = 'upload'">重选文件</NButton>
        <NButton type="primary" :loading="committing" @click="doCommit">确认导入</NButton>
      </div>
    </div>

    <div v-else-if="step === 'done' && commitResult" style="display: flex; flex-direction: column; gap: 12px">
      <div style="font-size: 14px">
        导入完成！共写入 <strong>{{ commitResult.importedCount }}</strong> 笔流水，批次号：<code>{{ commitResult.batchNo }}</code>
      </div>
      <div style="display: flex; gap: 8px">
        <NButton type="error" size="small" @click="doRollback">撤销本次导入</NButton>
        <NButton type="primary" size="small" @click="emit('update:show', false)">完成</NButton>
      </div>
    </div>
  </NModal>
</template>

<style scoped>
.preview-table { max-height: 380px; overflow-y: auto; border: 1px solid var(--border-color); border-radius: 8px; }
.preview-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 10px;
  font-size: 12px;
  border-bottom: 1px solid var(--border-color);
}
.col-date { width: 82px; flex-shrink: 0; }
.col-merchant { flex: 1; min-width: 100px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.col-amt { width: 70px; text-align: right; font-weight: 600; flex-shrink: 0; }
.col-reason { width: 120px; color: var(--text-secondary); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
</style>
