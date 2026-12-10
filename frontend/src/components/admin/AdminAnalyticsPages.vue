<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { NButton, NCard, NEmpty, NTag, useMessage } from 'naive-ui'
import { adminApi } from '../../api/admin'

const props = defineProps({
  page: { type: String, required: true }, // 'analytics-users' | 'analytics-modules' | 'analytics-health'
})

const message = useMessage()
const loading = ref(false)

const moduleRange = ref('30d')
const userDays = ref(14)
const healthDays = ref(14)

const userStats = ref(null)
const moduleStats = ref(null)
const healthStats = ref(null)

const PALETTE = [
  '#2563eb',
  '#10b981',
  '#f59e0b',
  '#ef4444',
  '#8b5cf6',
  '#ec4899',
  '#06b6d4',
  '#84cc16',
  '#f97316',
  '#6366f1',
  '#14b8a6',
  '#a855f7',
  '#e11d48',
]

// ==================== Module Usage Charts (Reference Screenshot #15) ====================
const maxRankVal = computed(() => {
  const arr = moduleStats.value?.operationRanking || []
  return Math.max(1, ...arr.map((x) => Number(x.value || 0)))
})

const moduleDonutSegments = computed(() => {
  const arr = (moduleStats.value?.moduleDataCounts || []).filter((x) => x.value > 0)
  const total = arr.reduce((s, x) => s + x.value, 0)
  if (!total) return { total: 0, items: [] }
  const radius = 58
  const circ = 2 * Math.PI * radius
  let offset = 0
  const items = arr.map((x, idx) => {
    const pct = x.value / total
    const len = pct * circ
    const seg = {
      name: x.name,
      value: x.value,
      percent: Math.round(pct * 100),
      color: PALETTE[idx % PALETTE.length],
      dash: `${len} ${circ - len}`,
      offset: -offset,
    }
    offset += len
    return seg
  })
  return { total, items }
})

function buildAreaPath(points, width = 760, height = 180, padX = 36, padY = 20) {
  if (!points || points.length === 0) return { line: '', area: '', dots: [], maxY: 1 }
  const maxY = Math.max(1, ...points.map((p) => Number(p.value || 0)))
  const usableW = width - padX * 2
  const usableH = height - padY * 2
  const step = points.length > 1 ? usableW / (points.length - 1) : 0
  const coords = points.map((p, i) => {
    const x = padX + i * step
    const y = padY + usableH - (Number(p.value || 0) / maxY) * usableH
    return { x, y, label: String(p.date || '').slice(5), value: Number(p.value || 0) }
  })
  const line = coords.map((c, i) => `${i === 0 ? 'M' : 'L'} ${c.x.toFixed(1)} ${c.y.toFixed(1)}`).join(' ')
  const baseY = (padY + usableH).toFixed(1)
  const area = `${line} L ${coords[coords.length - 1].x.toFixed(1)} ${baseY} L ${coords[0].x.toFixed(1)} ${baseY} Z`
  return { line, area, dots: coords, maxY }
}

const moduleOpsArea = computed(() => buildAreaPath(moduleStats.value?.dailyOpsTrend || []))
const userOpsArea = computed(() => buildAreaPath(userStats.value?.dailyActiveOps || []))
const healthStepsArea = computed(() =>
  buildAreaPath(
    (healthStats.value?.dailyTrend || []).map((p) => ({ date: p.date, value: p.avgSteps })),
    760,
    180
  )
)

async function loadData() {
  loading.value = true
  try {
    if (props.page === 'analytics-users') {
      userStats.value = await adminApi.getUserAnalytics(userDays.value)
    } else if (props.page === 'analytics-modules') {
      moduleStats.value = await adminApi.getModuleAnalytics(moduleRange.value)
    } else if (props.page === 'analytics-health') {
      healthStats.value = await adminApi.getHealthAnalytics(healthDays.value)
    }
  } catch (err) {
    message.error(err.message)
  } finally {
    loading.value = false
  }
}

watch(() => props.page, loadData)
onMounted(loadData)
</script>

<template>
  <!-- 1. 模块使用统计（对标案例图 15：左侧频次排行柱状图 + 右侧数据量环形图 + 底部系统操作量趋势面积图） -->
  <div v-if="page === 'analytics-modules'" style="display: flex; flex-direction: column; gap: 16px">
    <div class="grid-2" style="gap: 16px">
      <NCard :bordered="true" content-style="padding: 20px;">
        <div class="flex-between" style="margin-bottom: 16px">
          <h3 class="admin-page-title" style="margin: 0">模块操作频次排行</h3>
          <div class="flex-row" style="gap: 4px">
            <NButton
              v-for="opt in [
                { k: '7d', l: '近7天' },
                { k: '30d', l: '近30天' },
                { k: '365d', l: '近一年' },
              ]"
              :key="opt.k"
              size="tiny"
              :type="moduleRange === opt.k ? 'info' : 'default'"
              :secondary="moduleRange !== opt.k"
              @click="moduleRange = opt.k; loadData()"
            >
              {{ opt.l }}
            </NButton>
          </div>
        </div>

        <NEmpty
          v-if="!moduleStats?.operationRanking?.length"
          description="统计周期内暂无操作记录（在个人端或管理端执行增删改后会自动采集）"
          style="padding: 40px 0"
        />
        <div v-else style="display: flex; flex-direction: column; gap: 11px">
          <div
            v-for="(item, idx) in moduleStats.operationRanking"
            :key="item.name"
            style="display: grid; grid-template-columns: 76px 1fr 44px; align-items: center; gap: 10px"
          >
            <span style="font-size: 13px; text-align: right; color: var(--ink-2)">{{ item.name }}</span>
            <div style="height: 20px; background: var(--bg-soft); border-radius: 6px; overflow: hidden">
              <div
                :style="{
                  width: `${Math.max(8, Math.round((item.value / maxRankVal) * 100))}%`,
                  height: '100%',
                  background: PALETTE[(idx + 8) % PALETTE.length],
                  borderRadius: '6px',
                  transition: 'width 0.3s ease',
                }"
              />
            </div>
            <strong class="tnum" style="font-size: 13px; text-align: right">{{ item.value }}</strong>
          </div>
        </div>
      </NCard>

      <NCard :bordered="true" content-style="padding: 20px;">
        <h3 class="admin-page-title" style="margin: 0 0 14px">各模块数据量统计</h3>
        <NEmpty v-if="!moduleDonutSegments.total" description="暂无业务数据" style="padding: 40px 0" />
        <div v-else style="display: flex; align-items: center; gap: 18px; flex-wrap: wrap">
          <svg width="164" height="164" viewBox="0 0 164 164" style="flex-shrink: 0; margin: 0 auto">
            <circle cx="82" cy="82" r="58" fill="none" stroke="var(--bg-soft)" stroke-width="22" />
            <circle
              v-for="seg in moduleDonutSegments.items"
              :key="seg.name"
              cx="82"
              cy="82"
              r="58"
              fill="none"
              :stroke="seg.color"
              stroke-width="22"
              :stroke-dasharray="seg.dash"
              :stroke-dashoffset="seg.offset"
              transform="rotate(-90 82 82)"
            />
            <text x="82" y="78" text-anchor="middle" font-size="20" font-weight="700" fill="currentColor" class="tnum">
              {{ moduleDonutSegments.total }}
            </text>
            <text x="82" y="96" text-anchor="middle" font-size="11" fill="#94a3b8">总数据条数</text>
          </svg>

          <div style="flex: 1; min-width: 180px; display: grid; grid-template-columns: repeat(2, 1fr); gap: 8px 12px">
            <div v-for="seg in moduleDonutSegments.items" :key="seg.name" class="flex-row" style="gap: 6px; font-size: 12.5px">
              <span :style="{ width: '10px', height: '10px', borderRadius: '3px', background: seg.color, flexShrink: 0 }" />
              <span class="muted" style="flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap">{{ seg.name }}</span>
              <strong class="tnum">{{ seg.value }}</strong>
            </div>
          </div>
        </div>
      </NCard>
    </div>

    <NCard :bordered="true" content-style="padding: 20px;">
      <h3 class="admin-page-title" style="margin: 0 0 14px">系统操作量趋势</h3>
      <svg viewBox="0 0 760 195" style="width: 100%; height: 210px; display: block">
        <defs>
          <linearGradient id="adminOpsGrad" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stop-color="#2563eb" stop-opacity="0.28" />
            <stop offset="100%" stop-color="#2563eb" stop-opacity="0.02" />
          </linearGradient>
        </defs>
        <line x1="36" y1="160" x2="724" y2="160" stroke="var(--line)" stroke-width="1" />
        <line x1="36" y1="90" x2="724" y2="90" stroke="var(--line)" stroke-dasharray="4 4" stroke-width="1" />
        <line x1="36" y1="20" x2="724" y2="20" stroke="var(--line)" stroke-dasharray="4 4" stroke-width="1" />
        <text x="8" y="24" font-size="10.5" fill="#94a3b8">{{ moduleOpsArea.maxY }}</text>
        <text x="8" y="164" font-size="10.5" fill="#94a3b8">0</text>
        <path v-if="moduleOpsArea.area" :d="moduleOpsArea.area" fill="url(#adminOpsGrad)" />
        <path v-if="moduleOpsArea.line" :d="moduleOpsArea.line" fill="none" stroke="#2563eb" stroke-width="2.4" />
        <g v-for="(d, idx) in moduleOpsArea.dots" :key="idx">
          <circle :cx="d.x" :cy="d.y" r="3.2" fill="#2563eb" stroke="#fff" stroke-width="1.5">
            <title>{{ d.label }}: {{ d.value }} 次操作</title>
          </circle>
          <text
            v-if="idx === 0 || idx === moduleOpsArea.dots.length - 1 || idx % Math.max(1, Math.floor(moduleOpsArea.dots.length / 6)) === 0"
            :x="d.x"
            y="182"
            text-anchor="middle"
            font-size="10.5"
            fill="#94a3b8"
          >
            {{ d.label }}
          </text>
        </g>
      </svg>
    </NCard>
  </div>

  <!-- 2. 用户活跃度统计 -->
  <div v-else-if="page === 'analytics-users'" style="display: flex; flex-direction: column; gap: 16px">
    <div class="admin-kpi-grid">
      <NCard :bordered="true" content-style="padding: 18px 20px;">
        <div class="muted" style="font-size: 12.5px">累计注册用户</div>
        <div class="tnum" style="font-size: 28px; font-weight: 700; color: #2563eb; margin-top: 4px">
          {{ userStats?.totalUsers ?? 0 }}
        </div>
      </NCard>
      <NCard :bordered="true" content-style="padding: 18px 20px;">
        <div class="muted" style="font-size: 12.5px">启用状态账号</div>
        <div class="tnum" style="font-size: 28px; font-weight: 700; color: #10b981; margin-top: 4px">
          {{ userStats?.enabledUsers ?? 0 }}
        </div>
      </NCard>
      <NCard :bordered="true" content-style="padding: 18px 20px;">
        <div class="muted" style="font-size: 12.5px">近 {{ userDays }} 天活跃用户</div>
        <div class="tnum" style="font-size: 28px; font-weight: 700; color: #f59e0b; margin-top: 4px">
          {{ userStats?.activeUsersInRange ?? 0 }}
        </div>
      </NCard>
      <NCard :bordered="true" content-style="padding: 18px 20px;">
        <div class="muted" style="font-size: 12.5px">近 {{ userDays }} 天总操作次数</div>
        <div class="tnum" style="font-size: 28px; font-weight: 700; color: #8b5cf6; margin-top: 4px">
          {{ userStats?.totalOpsInRange ?? 0 }}
        </div>
      </NCard>
    </div>

    <NCard :bordered="true" content-style="padding: 20px;">
      <div class="flex-between" style="margin-bottom: 14px">
        <h3 class="admin-page-title" style="margin: 0">每日活跃操作趋势</h3>
        <div class="flex-row" style="gap: 6px">
          <NButton
            v-for="d in [7, 14, 30]"
            :key="d"
            size="tiny"
            :type="userDays === d ? 'info' : 'default'"
            :secondary="userDays !== d"
            @click="userDays = d; loadData()"
          >
            近 {{ d }} 天
          </NButton>
        </div>
      </div>
      <svg viewBox="0 0 760 195" style="width: 100%; height: 210px; display: block">
        <line x1="36" y1="160" x2="724" y2="160" stroke="var(--line)" stroke-width="1" />
        <path v-if="userOpsArea.area" :d="userOpsArea.area" fill="rgba(16, 185, 129, 0.16)" />
        <path v-if="userOpsArea.line" :d="userOpsArea.line" fill="none" stroke="#10b981" stroke-width="2.4" />
        <g v-for="(d, idx) in userOpsArea.dots" :key="idx">
          <circle :cx="d.x" :cy="d.y" r="3.2" fill="#10b981" stroke="#fff" stroke-width="1.5">
            <title>{{ d.label }}: {{ d.value }} 次操作</title>
          </circle>
          <text
            v-if="idx === 0 || idx === userOpsArea.dots.length - 1 || idx % Math.max(1, Math.floor(userOpsArea.dots.length / 6)) === 0"
            :x="d.x"
            y="182"
            text-anchor="middle"
            font-size="10.5"
            fill="#94a3b8"
          >
            {{ d.label }}
          </text>
        </g>
      </svg>
    </NCard>
  </div>

  <!-- 3. 健康数据统计 -->
  <div v-else style="display: flex; flex-direction: column; gap: 16px">
    <div class="admin-kpi-grid">
      <NCard :bordered="true" content-style="padding: 18px 20px;">
        <div class="muted" style="font-size: 12.5px">全站健康打卡条数</div>
        <div class="tnum" style="font-size: 26px; font-weight: 700; color: #2563eb; margin-top: 4px">
          {{ healthStats?.totalRecords ?? 0 }}
        </div>
      </NCard>
      <NCard :bordered="true" content-style="padding: 18px 20px;">
        <div class="flex-between">
          <span class="muted" style="font-size: 12.5px">日均步数</span>
          <NTag size="tiny" type="success" :bordered="false">达标 {{ healthStats?.stepsReachRate ?? 0 }}%</NTag>
        </div>
        <div class="tnum" style="font-size: 26px; font-weight: 700; color: #10b981; margin-top: 4px">
          {{ healthStats?.avgSteps ?? 0 }} <span class="muted" style="font-size: 12px; font-weight: 400">步</span>
        </div>
      </NCard>
      <NCard :bordered="true" content-style="padding: 18px 20px;">
        <div class="flex-between">
          <span class="muted" style="font-size: 12.5px">日均睡眠</span>
          <NTag size="tiny" type="info" :bordered="false">达标 {{ healthStats?.sleepReachRate ?? 0 }}%</NTag>
        </div>
        <div class="tnum" style="font-size: 26px; font-weight: 700; color: #8b5cf6; margin-top: 4px">
          {{ healthStats?.avgSleep ?? 0 }} <span class="muted" style="font-size: 12px; font-weight: 400">小时</span>
        </div>
      </NCard>
      <NCard :bordered="true" content-style="padding: 18px 20px;">
        <div class="flex-between">
          <span class="muted" style="font-size: 12.5px">日均饮水</span>
          <NTag size="tiny" type="warning" :bordered="false">达标 {{ healthStats?.waterReachRate ?? 0 }}%</NTag>
        </div>
        <div class="tnum" style="font-size: 26px; font-weight: 700; color: #06b6d4; margin-top: 4px">
          {{ healthStats?.avgWater ?? 0 }} <span class="muted" style="font-size: 12px; font-weight: 400">ml</span>
        </div>
      </NCard>
    </div>

    <NCard :bordered="true" content-style="padding: 20px;">
      <div class="flex-between" style="margin-bottom: 14px">
        <h3 class="admin-page-title" style="margin: 0">全体用户日均步数趋势</h3>
        <div class="flex-row" style="gap: 6px">
          <NButton
            v-for="d in [7, 14, 30]"
            :key="d"
            size="tiny"
            :type="healthDays === d ? 'info' : 'default'"
            :secondary="healthDays !== d"
            @click="healthDays = d; loadData()"
          >
            近 {{ d }} 天
          </NButton>
        </div>
      </div>
      <svg viewBox="0 0 760 195" style="width: 100%; height: 210px; display: block">
        <line x1="36" y1="160" x2="724" y2="160" stroke="var(--line)" stroke-width="1" />
        <text x="4" y="24" font-size="10.5" fill="#94a3b8">{{ healthStepsArea.maxY }}</text>
        <path v-if="healthStepsArea.area" :d="healthStepsArea.area" fill="rgba(37, 99, 235, 0.14)" />
        <path v-if="healthStepsArea.line" :d="healthStepsArea.line" fill="none" stroke="#2563eb" stroke-width="2.4" />
        <g v-for="(d, idx) in healthStepsArea.dots" :key="idx">
          <circle :cx="d.x" :cy="d.y" r="3.2" fill="#2563eb" stroke="#fff" stroke-width="1.5">
            <title>{{ d.label }}: 平均 {{ d.value }} 步</title>
          </circle>
          <text
            v-if="idx === 0 || idx === healthStepsArea.dots.length - 1 || idx % Math.max(1, Math.floor(healthStepsArea.dots.length / 6)) === 0"
            :x="d.x"
            y="182"
            text-anchor="middle"
            font-size="10.5"
            fill="#94a3b8"
          >
            {{ d.label }}
          </text>
        </g>
      </svg>
    </NCard>
  </div>
</template>
