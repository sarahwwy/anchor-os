<script setup>
import { computed, ref } from 'vue'
import { NButton, NInput, NInputNumber, NModal, NProgress, NTag, useMessage } from 'naive-ui'
import { healthExtraApi } from '../api/healthExtra'

const props = defineProps({
  plan: { type: Object, required: true },
})

const emit = defineEmits(['updated'])
const message = useMessage()

const modalOpen = ref(false)
const modalMode = ref('PURCHASE') // PURCHASE | ADJUST
const qty = ref(10)
const note = ref('')
const logsOpen = ref(false)
const logs = ref([])

const progressPercent = computed(() => {
  if (props.plan.stockStatus === 'UNMANAGED') return 0
  if (props.plan.stockStatus === 'EMPTY') return 0
  const threshold = props.plan.refillThresholdDays || 7
  const days = props.plan.daysLeft || 0
  return Math.min(100, Math.round((days / Math.max(threshold * 2, 14)) * 100))
})

const progressStatus = computed(() => {
  if (props.plan.stockStatus === 'EMPTY') return 'error'
  if (props.plan.stockStatus === 'LOW') return 'warning'
  return 'success'
})

function openAdjust(mode) {
  modalMode.value = mode
  qty.value = mode === 'PURCHASE' ? 10 : Number(props.plan.stockQuantity || 0)
  note.value = ''
  modalOpen.value = true
}

async function submitAdjust() {
  try {
    await healthExtraApi.adjustMedicationStock(props.plan.id, {
      changeType: modalMode.value,
      quantity: qty.value,
      note: note.value,
    })
    modalOpen.value = false
    message.success(modalMode.value === 'PURCHASE' ? '补货已入库' : '库存已校正')
    emit('updated')
  } catch (err) {
    message.error(err.message)
  }
}

async function openLogs() {
  try {
    logs.value = await healthExtraApi.listMedicationStockLogs(props.plan.id)
    logsOpen.value = true
  } catch (err) {
    message.error(err.message)
  }
}
</script>

<template>
  <div class="stock-box">
    <div v-if="plan.expiryStatus === 'EXPIRED'" class="expiry-warn expired">
      ⚠️ 该药品已过有效期（{{ plan.expiryDate }}），请勿服用！
    </div>
    <div v-else-if="plan.expiryStatus === 'EXPIRING'" class="expiry-warn expiring">
      ⏳ 有效期临近：{{ plan.expiryDate }}
    </div>

    <div v-if="plan.stockStatus !== 'UNMANAGED'" class="stock-inner">
      <div class="stock-head">
        <span>
          库存：<strong>{{ plan.stockQuantity }}</strong> {{ plan.stockUnit || '份' }}
          <span v-if="plan.daysLeft !== null" class="muted">
            · 预计可用 {{ plan.daysLeft }} 天（{{ plan.runOutDate }} 用完）
          </span>
        </span>
        <NTag v-if="plan.stockStatus === 'EMPTY'" size="tiny" type="error">库存已用完</NTag>
        <NTag v-else-if="plan.stockStatus === 'LOW'" size="tiny" type="warning">建议补药</NTag>
      </div>
      <NProgress
        type="line"
        :percentage="progressPercent"
        :status="progressStatus"
        :show-indicator="false"
        style="margin: 4px 0 6px"
      />
      <div class="stock-ops">
        <NButton size="tiny" @click="openAdjust('PURCHASE')">+ 补货</NButton>
        <NButton size="tiny" quaternary @click="openAdjust('ADJUST')">盘点</NButton>
        <NButton size="tiny" quaternary @click="openLogs">流水</NButton>
      </div>
    </div>
    <div v-else class="stock-unmanaged">
      <NButton size="tiny" quaternary @click="openAdjust('PURCHASE')">开启库存管理</NButton>
    </div>

    <NModal
      v-model:show="modalOpen"
      preset="card"
      :title="modalMode === 'PURCHASE' ? `补货：${plan.drugName}` : `盘点校正：${plan.drugName}`"
      style="width: 380px; max-width: 92vw"
    >
      <div style="display: flex; flex-direction: column; gap: 10px">
        <label style="font-size: 12px">
          {{ modalMode === 'PURCHASE' ? '本次购入数量' : '当前实际库存' }}
          <NInputNumber v-model:value="qty" :min="modalMode === 'PURCHASE' ? 0.01 : 0" :precision="2" style="width: 100%; margin-top: 4px" />
        </label>
        <label style="font-size: 12px">
          备注
          <NInput v-model:value="note" placeholder="可选" style="margin-top: 4px" />
        </label>
      </div>
      <template #footer>
        <div style="display: flex; justify-content: flex-end; gap: 8px">
          <NButton @click="modalOpen = false">取消</NButton>
          <NButton type="primary" @click="submitAdjust">确认</NButton>
        </div>
      </template>
    </NModal>

    <NModal v-model:show="logsOpen" preset="card" :title="`库存流水：${plan.drugName}`" style="width: 460px; max-width: 92vw">
      <div v-if="logs.length" style="display: flex; flex-direction: column; gap: 6px; max-height: 320px; overflow-y: auto">
        <div v-for="l in logs" :key="l.id" style="display: flex; justify-content: space-between; font-size: 13px; padding: 6px 0; border-bottom: 1px solid var(--border-color)">
          <span>{{ l.logDate }} · {{ l.changeType }} · {{ l.note }}</span>
          <strong :style="{ color: Number(l.quantity) >= 0 ? '#18a058' : '#d03050' }">
            {{ Number(l.quantity) >= 0 ? '+' : '' }}{{ l.quantity }}
          </strong>
        </div>
      </div>
      <div v-else class="muted" style="font-size: 13px">暂无库存变动记录</div>
    </NModal>
  </div>
</template>

<style scoped>
.stock-box { margin-top: 10px; }
.expiry-warn { font-size: 12px; padding: 4px 8px; border-radius: 6px; margin-bottom: 6px; }
.expiry-warn.expired { background: rgba(208, 48, 80, 0.12); color: #d03050; font-weight: 600; }
.expiry-warn.expiring { background: rgba(240, 160, 32, 0.12); color: #d97706; }
.stock-inner { padding: 8px 10px; border-radius: 8px; border: 1px solid var(--border-color); }
.stock-head { display: flex; justify-content: space-between; align-items: center; font-size: 12px; gap: 6px; }
.stock-ops { display: flex; gap: 6px; }
.stock-unmanaged { display: flex; justify-content: flex-end; }
.muted { opacity: 0.7; }
</style>
