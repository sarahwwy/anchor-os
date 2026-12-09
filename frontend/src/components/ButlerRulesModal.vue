<script setup>
import { ref, watch } from 'vue'
import {
  NButton,
  NEmpty,
  NInputNumber,
  NModal,
  NSwitch,
  NTab,
  NTabs,
  NTag,
  useMessage,
} from 'naive-ui'
import { api } from '../api/client'

const props = defineProps({
  show: { type: Boolean, default: false },
})

const emit = defineEmits(['update:show', 'patrolled'])
const message = useMessage()

const activeTab = ref('rules')
const rules = ref([])
const logs = ref([])
const loading = ref(false)
const patrolling = ref(false)
const savingKey = ref('')

const catLabelMap = {
  HEALTH: '健康',
  FINANCE: '财务',
  LIFE: '生活',
  MIND: '思维',
  GENERAL: '通用',
}

async function loadAll() {
  loading.value = true
  try {
    const [rList, lList] = await Promise.all([api.listButlerRules(), api.listButlerRuleLogs()])
    rules.value = (rList || []).map((r) => ({ ...r }))
    logs.value = lList || []
  } catch (err) {
    message.error(err.message || '加载巡检规则失败')
  } finally {
    loading.value = false
  }
}

watch(
  () => props.show,
  (v) => {
    if (v) loadAll()
  }
)

async function saveRule(rule) {
  savingKey.value = rule.ruleKey
  try {
    const updated = await api.updateButlerRule(rule.ruleKey, {
      enabled: rule.enabled,
      thresholdValue: rule.thresholdValue,
      daysWindow: rule.daysWindow,
    })
    Object.assign(rule, updated)
    message.success(`已保存「${rule.ruleName}」`)
  } catch (err) {
    message.error(err.message || '保存规则失败')
  } finally {
    savingKey.value = ''
  }
}

async function runPatrolNow() {
  patrolling.value = true
  try {
    await api.runButlerPatrol()
    await loadAll()
    emit('patrolled')
    message.success('已完成一次全库巡检并记录日志')
  } catch (err) {
    message.error(err.message)
  } finally {
    patrolling.value = false
  }
}

function formatTime(iso) {
  if (!iso) return ''
  const d = new Date(iso)
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getMonth() + 1}/${d.getDate()} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}
</script>

<template>
  <NModal
    :show="show"
    preset="card"
    title="管家巡检规则与执行日志"
    style="width: min(720px, 95vw)"
    @update:show="(v) => emit('update:show', v)"
  >
    <div style="display: flex; flex-direction: column; gap: 14px">
      <div class="flex-between" style="flex-wrap: wrap; gap: 10px">
        <NTabs v-model:value="activeTab" type="segment" size="small" style="width: 260px">
          <NTab name="rules">规则开关与阈值 ({{ rules.length }})</NTab>
          <NTab name="logs">执行日志 ({{ logs.length }})</NTab>
        </NTabs>
        <NButton size="small" type="primary" secondary :loading="patrolling" @click="runPatrolNow">
          立即执行巡检
        </NButton>
      </div>

      <!-- Tab 1: 规则开关与阈值 -->
      <div v-if="activeTab === 'rules'" class="rules-scroll">
        <div v-for="r in rules" :key="r.ruleKey" class="rule-row">
          <div class="rule-main">
            <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
              <strong style="font-size: 13.5px">{{ r.ruleName }}</strong>
              <NTag size="tiny" :bordered="false">{{ catLabelMap[r.category] || r.category }}</NTag>
            </div>
            <div class="muted" style="font-size: 12px; margin-top: 2px">{{ r.description }}</div>
          </div>

          <div class="rule-controls">
            <div v-if="r.daysWindow !== null && r.daysWindow !== undefined" class="param-box">
              <span class="param-lbl">天数</span>
              <NInputNumber
                v-model:value="r.daysWindow"
                size="tiny"
                :min="0"
                :max="365"
                style="width: 78px"
                @blur="saveRule(r)"
              />
            </div>
            <div v-if="r.thresholdValue !== null && r.thresholdValue !== undefined" class="param-box">
              <span class="param-lbl">阈值{{ r.unit ? `(${r.unit})` : '' }}</span>
              <NInputNumber
                v-model:value="r.thresholdValue"
                size="tiny"
                :min="1"
                :max="100"
                style="width: 82px"
                @blur="saveRule(r)"
              />
            </div>
            <NSwitch
              v-model:value="r.enabled"
              size="small"
              :loading="savingKey === r.ruleKey"
              @update:value="saveRule(r)"
            />
          </div>
        </div>
      </div>

      <!-- Tab 2: 执行日志 -->
      <div v-else class="rules-scroll">
        <NEmpty v-if="!loading && logs.length === 0" description="暂无巡检执行记录，点击右上角「立即执行巡检」开始" />
        <div v-for="lg in logs" :key="lg.id" class="log-row">
          <div class="flex-between" style="gap: 8px">
            <div class="flex-row" style="gap: 6px">
              <NTag size="tiny" :type="lg.triggerSource === 'SCHEDULED' ? 'info' : 'success'" :bordered="false">
                {{ lg.triggerSource === 'SCHEDULED' ? '定时巡检' : '手动触发' }}
              </NTag>
              <span style="font-size: 13px; font-weight: 500">{{ lg.summary }}</span>
            </div>
            <span class="muted tnum" style="font-size: 12px; flex-shrink: 0">{{ formatTime(lg.executedAt) }}</span>
          </div>
        </div>
      </div>
    </div>
  </NModal>
</template>

<style scoped>
.rules-scroll {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 58vh;
  overflow-y: auto;
  padding-right: 2px;
}
.rule-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding: 10px 12px;
  border-radius: 12px;
  background: var(--bg-soft);
  border: 1px solid var(--line);
  flex-wrap: wrap;
}
.rule-main {
  flex: 1;
  min-width: 220px;
}
.rule-controls {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}
.param-box {
  display: flex;
  align-items: center;
  gap: 4px;
}
.param-lbl {
  font-size: 11.5px;
  color: var(--ink-3);
}
.log-row {
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--bg-soft);
  border: 1px solid var(--line);
}
</style>
