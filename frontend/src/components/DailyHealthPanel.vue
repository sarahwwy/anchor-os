<script setup>
import { computed, onMounted, ref } from 'vue'
import { NButton, NCard, NEmpty, NInput, NInputNumber, NModal, NTab, NTabs, NTag, useMessage } from 'naive-ui'
import { stageBApi } from '../api/stageB'

const message = useMessage()
const rangeDays = ref(7)
const overview = ref({
  todayLog: null,
  logs: [],
  standards: [],
  avgSteps: 0,
  avgSleep: 0,
  avgWater: 0,
  latestWeight: null,
})

const showLogModal = ref(false)
const showStdModal = ref(false)
const saving = ref(false)
const form = ref({
  logDate: new Date().toISOString().slice(0, 10),
  steps: null,
  sleepHours: null,
  sleepQuality: 4,
  waterMl: null,
  weightKg: null,
  dietNote: '',
})
const stdDrafts = ref([])

const stdMap = computed(() => {
  const m = {}
  for (const s of overview.value.standards || []) m[s.standardKey] = s
  return m
})

const maxSteps = computed(() => {
  const target = stdMap.value.daily_steps?.targetValue || 8000
  const m = (overview.value.logs || []).reduce((acc, l) => Math.max(acc, l.steps || 0), target)
  return m || 8000
})

const maxSleep = computed(() => {
  const m = (overview.value.logs || []).reduce((acc, l) => Math.max(acc, l.sleepHours || 0), 9)
  return m || 10
})

async function load() {
  try {
    overview.value = await stageBApi.getDailyHealth(rangeDays.value)
  } catch (err) {
    message.error(err.message || '加载日常健康数据失败')
  }
}

function openTodayLog() {
  const t = overview.value.todayLog
  form.value = {
    logDate: new Date().toISOString().slice(0, 10),
    steps: t?.steps ?? null,
    sleepHours: t?.sleepHours ?? null,
    sleepQuality: t?.sleepQuality ?? 4,
    waterMl: t?.waterMl ?? null,
    weightKg: t?.weightKg ?? overview.value.latestWeight ?? null,
    dietNote: t?.dietNote || '',
  }
  showLogModal.value = true
}

async function saveLog() {
  saving.value = true
  try {
    await stageBApi.upsertDailyHealth(form.value)
    message.success('日常健康记录已保存 ✓')
    showLogModal.value = false
    await load()
  } catch (err) {
    message.error(err.message)
  } finally {
    saving.value = false
  }
}

function openStdModal() {
  stdDrafts.value = (overview.value.standards || []).map((s) => ({ ...s }))
  showStdModal.value = true
}

async function saveStandards() {
  try {
    for (const s of stdDrafts.value) {
      await stageBApi.updateHealthStandard(s.standardKey, Number(s.targetValue))
    }
    message.success('健康标准目标已更新')
    showStdModal.value = false
    await load()
  } catch (err) {
    message.error(err.message)
  }
}

async function quickWater(delta) {
  const cur = overview.value.todayLog?.waterMl || 0
  try {
    await stageBApi.upsertDailyHealth({
      logDate: new Date().toISOString().slice(0, 10),
      waterMl: cur + delta,
    })
    message.success(`今日饮水 +${delta}ml`)
    await load()
  } catch (err) {
    message.error(err.message)
  }
}

function switchDays(d) {
  rangeDays.value = Number(d)
  load()
}

onMounted(load)
</script>

<template>
  <div class="dh-wrap">
    <div class="flex-between" style="flex-wrap: wrap; gap: 10px">
      <div class="flex-row" style="gap: 8px; flex-wrap: wrap">
        <NTag size="small" type="warning" :bordered="false" class="tnum">
          步数目标：{{ overview.todayLog?.steps ?? 0 }} / {{ stdMap.daily_steps?.targetValue ?? 8000 }} 步
        </NTag>
        <NTag size="small" type="info" :bordered="false" class="tnum">
          睡眠目标：{{ overview.todayLog?.sleepHours ?? 0 }} / {{ stdMap.sleep_duration?.targetValue ?? 7.5 }} 小时
        </NTag>
        <NTag size="small" type="success" :bordered="false" class="tnum">
          饮水目标：{{ overview.todayLog?.waterMl ?? 0 }} / {{ stdMap.daily_water?.targetValue ?? 2000 }} ml
        </NTag>
      </div>
      <div class="flex-row" style="gap: 8px">
        <NButton size="small" secondary @click="quickWater(250)">💧 +250ml</NButton>
        <NButton size="small" secondary @click="openStdModal">健康标准</NButton>
        <NButton size="small" type="primary" @click="openTodayLog">+ 记录今日健康</NButton>
      </div>
    </div>

    <!-- 4 格今日轻量指标卡片 -->
    <div class="dh-kpis">
      <NCard :bordered="true" content-style="padding: 16px;">
        <div class="muted" style="font-size: 12px">🏃 今日步数</div>
        <div class="dh-val tnum">{{ overview.todayLog?.steps ?? '-' }}</div>
        <div class="muted tnum" style="font-size: 11.5px">近{{ rangeDays }}天均值 {{ overview.avgSteps }}</div>
      </NCard>
      <NCard :bordered="true" content-style="padding: 16px;">
        <div class="muted" style="font-size: 12px">🌙 昨晚睡眠</div>
        <div class="dh-val tnum">
          {{ overview.todayLog?.sleepHours != null ? `${overview.todayLog.sleepHours} h` : '-' }}
        </div>
        <div class="muted tnum" style="font-size: 11.5px">
          近{{ rangeDays }}天均值 {{ overview.avgSleep }} h
          <span v-if="overview.todayLog?.sleepQuality"> · {{ '★'.repeat(overview.todayLog.sleepQuality) }}</span>
        </div>
      </NCard>
      <NCard :bordered="true" content-style="padding: 16px;">
        <div class="muted" style="font-size: 12px">💧 今日饮水</div>
        <div class="dh-val tnum">
          {{ overview.todayLog?.waterMl != null ? `${overview.todayLog.waterMl} ml` : '-' }}
        </div>
        <div class="muted tnum" style="font-size: 11.5px">近{{ rangeDays }}天均值 {{ overview.avgWater }} ml</div>
      </NCard>
      <NCard :bordered="true" content-style="padding: 16px;">
        <div class="muted" style="font-size: 12px">⚖️ 最新体重</div>
        <div class="dh-val tnum">{{ overview.latestWeight != null ? `${overview.latestWeight} kg` : '-' }}</div>
        <div class="muted tnum" style="font-size: 11.5px">目标 {{ stdMap.target_weight?.targetValue ?? 65 }} kg</div>
      </NCard>
    </div>

    <!-- 近 7 / 30 天趋势图 -->
    <NCard :bordered="true" content-style="padding: 18px 20px;">
      <div class="flex-between" style="margin-bottom: 14px; flex-wrap: wrap; gap: 8px">
        <strong style="font-size: 15px">📈 步数与睡眠趋势</strong>
        <NTabs :value="String(rangeDays)" type="segment" size="small" style="width: 170px" @update:value="switchDays">
          <NTab name="7">近 7 天</NTab>
          <NTab name="30">近 30 天</NTab>
        </NTabs>
      </div>

      <div v-if="overview.logs && overview.logs.length" class="grid-2" style="gap: 16px">
        <div>
          <div class="muted" style="font-size: 12px; margin-bottom: 8px">每日步数</div>
          <div class="trend-bars">
            <div v-for="l in overview.logs" :key="`s-${l.id}`" class="tbar-col">
              <div class="tbar-track">
                <div
                  class="tbar-fill green"
                  :style="{ height: `${Math.max(4, Math.round(((l.steps || 0) / maxSteps) * 100))}%` }"
                  :title="`${l.logDate}: ${l.steps || 0} 步`"
                />
              </div>
              <span class="tbar-lbl tnum">{{ String(l.logDate).slice(5) }}</span>
            </div>
          </div>
        </div>
        <div>
          <div class="muted" style="font-size: 12px; margin-bottom: 8px">每日睡眠 (小时)</div>
          <div class="trend-bars">
            <div v-for="l in overview.logs" :key="`sl-${l.id}`" class="tbar-col">
              <div class="tbar-track">
                <div
                  class="tbar-fill blue"
                  :style="{ height: `${Math.max(4, Math.round(((l.sleepHours || 0) / maxSleep) * 100))}%` }"
                  :title="`${l.logDate}: ${l.sleepHours || 0} 小时`"
                />
              </div>
              <span class="tbar-lbl tnum">{{ String(l.logDate).slice(5) }}</span>
            </div>
          </div>
        </div>
      </div>
      <NEmpty v-else description="暂无日常健康记录，点击右上角「+ 记录今日健康」开始" style="padding: 20px 0" />
    </NCard>

    <!-- 最近记录明细 -->
    <NCard v-if="overview.logs && overview.logs.length" :bordered="true" title="历史打卡记录" size="small">
      <div style="display: flex; flex-direction: column; gap: 8px">
        <div v-for="l in [...overview.logs].reverse()" :key="l.id" class="log-item">
          <div class="flex-between" style="flex-wrap: wrap; gap: 8px">
            <strong class="tnum">{{ l.logDate }}</strong>
            <div class="flex-row tnum" style="gap: 12px; font-size: 12.5px; flex-wrap: wrap">
              <span v-if="l.steps != null">🏃 {{ l.steps }} 步</span>
              <span v-if="l.sleepHours != null">🌙 {{ l.sleepHours }}h {{ l.sleepQuality ? `(${l.sleepQuality}★)` : '' }}</span>
              <span v-if="l.waterMl != null">💧 {{ l.waterMl }}ml</span>
              <span v-if="l.weightKg != null">⚖️ {{ l.weightKg }}kg</span>
            </div>
          </div>
          <div v-if="l.dietNote" class="muted" style="font-size: 12.5px; margin-top: 4px">🍽️ 饮食：{{ l.dietNote }}</div>
        </div>
      </div>
    </NCard>

    <!-- 记录今日健康弹窗 -->
    <NModal v-model:show="showLogModal" preset="card" title="记录日常健康" style="width: min(500px, 94vw)">
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div class="grid-2">
          <div>
            <label class="field-label">日期</label>
            <input v-model="form.logDate" type="date" class="field" />
          </div>
          <div>
            <label class="field-label">今日步数</label>
            <NInputNumber v-model:value="form.steps" :min="0" :step="500" style="width: 100%" placeholder="如 8000" />
          </div>
        </div>
        <div class="grid-2">
          <div>
            <label class="field-label">睡眠时长 (小时)</label>
            <NInputNumber v-model:value="form.sleepHours" :min="0" :max="24" :step="0.5" :precision="1" style="width: 100%" />
          </div>
          <div>
            <label class="field-label">睡眠质量 (1~5 星)</label>
            <NInputNumber v-model:value="form.sleepQuality" :min="1" :max="5" style="width: 100%" />
          </div>
        </div>
        <div class="grid-2">
          <div>
            <label class="field-label">饮水量 (ml)</label>
            <NInputNumber v-model:value="form.waterMl" :min="0" :step="250" style="width: 100%" placeholder="如 2000" />
          </div>
          <div>
            <label class="field-label">体重 (kg)</label>
            <NInputNumber v-model:value="form.weightKg" :min="20" :max="250" :step="0.2" :precision="1" style="width: 100%" />
          </div>
        </div>
        <div>
          <label class="field-label">饮食记录（可选）</label>
          <NInput v-model:value="form.dietNote" type="textarea" :rows="2" placeholder="如：早餐燕麦牛奶，午餐鸡胸沙拉..." />
        </div>
        <div class="modal-actions">
          <NButton @click="showLogModal = false">取消</NButton>
          <NButton type="primary" :loading="saving" @click="saveLog">保存打卡</NButton>
        </div>
      </div>
    </NModal>

    <!-- 健康标准配置弹窗 -->
    <NModal v-model:show="showStdModal" preset="card" title="个人健康标准配置" style="width: min(440px, 94vw)">
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div v-for="s in stdDrafts" :key="s.standardKey" class="flex-between" style="gap: 12px">
          <span style="font-size: 13.5px; font-weight: 500">{{ s.name }}</span>
          <div class="flex-row" style="gap: 6px">
            <NInputNumber v-model:value="s.targetValue" size="small" :min="1" style="width: 120px" />
            <span class="muted" style="font-size: 12px; min-width: 28px">{{ s.unit }}</span>
          </div>
        </div>
        <div class="modal-actions">
          <NButton @click="showStdModal = false">取消</NButton>
          <NButton type="primary" @click="saveStandards">保存标准</NButton>
        </div>
      </div>
    </NModal>
  </div>
</template>

<style scoped>
.dh-wrap { display: flex; flex-direction: column; gap: 14px; }
.dh-kpis { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 12px; }
@media (max-width: 820px) { .dh-kpis { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
.dh-val { font-size: 24px; font-weight: 700; margin: 4px 0; }
.trend-bars { display: flex; align-items: flex-end; gap: 6px; height: 110px; }
.tbar-col { flex: 1; display: flex; flex-direction: column; align-items: center; gap: 4px; height: 100%; }
.tbar-track { flex: 1; width: 100%; max-width: 22px; background: var(--bg-soft); border-radius: 6px; display: flex; align-items: flex-end; overflow: hidden; }
.tbar-fill { width: 100%; border-radius: 6px 6px 0 0; }
.tbar-fill.green { background: linear-gradient(180deg, #10b981, #059669); }
.tbar-fill.blue { background: linear-gradient(180deg, #3b82f6, #2563eb); }
.tbar-lbl { font-size: 10px; color: var(--ink-3); }
.log-item { padding: 10px 12px; border-radius: 10px; background: var(--bg-soft); border: 1px solid var(--line); }
</style>
