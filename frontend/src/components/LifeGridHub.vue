<script setup>
import { computed, onMounted, ref } from 'vue'
import { NButton, NModal, NSwitch } from 'naive-ui'
import { ledgerApi } from '../api/ledger'

const props = defineProps({
  hiddenModules: { type: Array, default: () => [] },
  counts: {
    type: Object,
    default: () => ({}),
  },
})

const emit = defineEmits(['open-module', 'update:hidden-modules'])

const showCustomize = ref(false)
const recentEntries = ref([])

const allModules = [
  {
    key: 'ledger',
    title: '收支记账',
    desc: '多账户流水与预算',
    icon: '💳',
    bg: '#e8f8f1',
    color: '#0ea96e',
    target: 'finance/ledger',
    group: '日常高频',
  },
  {
    key: 'medications',
    title: '用药与库存',
    desc: '服药打卡与余量提醒',
    icon: '💊',
    bg: '#eaf3ff',
    color: '#2b7ff7',
    target: 'health/medications',
    group: '日常高频',
  },
  {
    key: 'habits',
    title: '习惯打卡',
    desc: '7 天轻节律养成',
    icon: '⭐',
    bg: '#fff6e0',
    color: '#d97706',
    target: 'life/habits',
    group: '日常高频',
  },
  {
    key: 'board',
    title: '番茄专注',
    desc: '专注计时与想法停放',
    icon: '🍅',
    bg: '#fdecec',
    color: '#e03e3e',
    target: 'board',
    group: '日常高频',
  },
  {
    key: 'daily_health',
    title: '日常健康',
    desc: '步数/睡眠/饮水与标准',
    icon: '💧',
    bg: '#e6fcf5',
    color: '#0ca678',
    target: 'health/daily',
    group: '日常高频',
  },
  {
    key: 'milestones',
    title: '主线与目标',
    desc: '阶段里程碑拆解',
    icon: '🎯',
    bg: '#edf2ff',
    color: '#4c6ef5',
    target: 'work/milestones',
    group: '成长与思考',
  },
  {
    key: 'goals',
    title: '并行目标',
    desc: '多目标拆解与子任务进度',
    icon: '🏁',
    bg: '#e7f5ff',
    color: '#1971c2',
    target: 'work/goals',
    group: '成长与思考',
  },
  {
    key: 'mind',
    title: '想法与学习',
    desc: '灵感孵化与知识卡',
    icon: '💡',
    bg: '#fff4e6',
    color: '#e8590c',
    target: 'work/mind',
    group: '成长与思考',
  },
  {
    key: 'review',
    title: '每日复盘',
    desc: '14 天精力与收获',
    icon: '📝',
    bg: '#f3f0ff',
    color: '#7950f2',
    target: 'review/daily',
    group: '成长与思考',
  },
  {
    key: 'pipeline',
    title: '求职投递',
    desc: '投递进度看板',
    icon: '💼',
    bg: '#e7f5ff',
    color: '#1971c2',
    target: 'work/pipeline',
    group: '成长与思考',
  },
  {
    key: 'health_cases',
    title: '病程与就诊',
    desc: '就医记录与化验单',
    icon: '🏥',
    bg: '#fff0f6',
    color: '#d6336c',
    target: 'health/cases',
    group: '健康与财务档案',
  },
  {
    key: 'indicators',
    title: '体检指标',
    desc: '24 项指标趋势对比',
    icon: '📈',
    bg: '#e6fcf5',
    color: '#0ca678',
    target: 'health/indicators',
    group: '健康与财务档案',
  },
  {
    key: 'workouts',
    title: '运动体征',
    desc: '运动时长与体重记录',
    icon: '🏃',
    bg: '#ebfbee',
    color: '#2f9e44',
    target: 'health/workouts',
    group: '健康与财务档案',
  },
  {
    key: 'snapshots',
    title: '资产快照',
    desc: '净资产与自由跑道',
    icon: '🏦',
    bg: '#e8f8f1',
    color: '#099268',
    target: 'finance/snapshots',
    group: '健康与财务档案',
  },
  {
    key: 'subscriptions',
    title: '固定订阅',
    desc: '月付/年付续费防踩坑',
    icon: '🔁',
    bg: '#f3f0ff',
    color: '#6741d9',
    target: 'finance/subscriptions',
    group: '健康与财务档案',
  },
  {
    key: 'documents',
    title: '证件保单',
    desc: '护照/合同到期预警',
    icon: '🪪',
    bg: '#fff9db',
    color: '#c27803',
    target: 'finance/documents',
    group: '健康与财务档案',
  },
  {
    key: 'inventory',
    title: '物品与借还',
    desc: '居家收纳位置与借还提醒',
    icon: '📦',
    bg: '#fff4e6',
    color: '#d9480f',
    target: 'life/inventory',
    group: '生活与人脉',
  },
  {
    key: 'diary',
    title: '随手日记',
    desc: '图文心情与标签搜索',
    icon: '📓',
    bg: '#f3f0ff',
    color: '#7950f2',
    target: 'life/diary',
    group: '生活与人脉',
  },
  {
    key: 'media',
    title: '书影音馆',
    desc: '书、电影、剧与播客',
    icon: '📚',
    bg: '#e7f5ff',
    color: '#1c7ed6',
    target: 'life/media',
    group: '生活与人脉',
  },
  {
    key: 'trips',
    title: '旅行足迹',
    desc: '行程规划与回忆',
    icon: '✈️',
    bg: '#e3fafc',
    color: '#0b7285',
    target: 'life/trips',
    group: '生活与人脉',
  },
  {
    key: 'people',
    title: '重要人脉',
    desc: '亲友生日与联系周期',
    icon: '🤝',
    bg: '#fff0f6',
    color: '#c2255c',
    target: 'life/people',
    group: '生活与人脉',
  },
]

const hiddenSet = computed(() => new Set(props.hiddenModules || []))

const groupedVisible = computed(() => {
  const groups = []
  const map = new Map()
  for (const mod of allModules) {
    if (hiddenSet.value.has(mod.key)) continue
    if (!map.has(mod.group)) {
      const g = { name: mod.group, items: [] }
      map.set(mod.group, g)
      groups.push(g)
    }
    map.get(mod.group).items.push(mod)
  }
  return groups
})

function toggleModule(key, visible) {
  const next = new Set(props.hiddenModules || [])
  if (visible) next.delete(key)
  else next.add(key)
  emit('update:hidden-modules', Array.from(next))
}

function formatMoney(v) {
  return Number(v || 0).toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })
}

async function loadRecentEntries() {
  try {
    const res = await ledgerApi.listEntries({ page: 1, size: 5 })
    recentEntries.value = res?.items || []
  } catch {
    recentEntries.value = []
  }
}

onMounted(loadRecentEntries)
</script>

<template>
  <div class="vault-wrap">
    <div class="vault-head">
      <div>
        <h2 class="vault-title">生活管理</h2>
        <p class="vault-sub">按需点开你需要的工具，不常用的可以随时隐藏</p>
      </div>
      <NButton size="small" secondary @click="showCustomize = true">定制模块</NButton>
    </div>

    <div v-for="g in groupedVisible" :key="g.name" class="vault-section">
      <div class="vault-section-title">{{ g.name }}</div>
      <div class="vault-grid">
        <button
          v-for="mod in g.items"
          :key="mod.key"
          type="button"
          class="vault-card"
          @click="emit('open-module', mod.target)"
        >
          <div class="vault-icon" :style="{ background: mod.bg, color: mod.color }">
            {{ mod.icon }}
          </div>
          <div class="vault-card-title">{{ mod.title }}</div>
          <div class="vault-card-desc">{{ mod.desc }}</div>
        </button>
      </div>
    </div>

    <!-- 最近收支（对标清爽小程序风格） -->
    <div v-if="!hiddenSet.has('ledger')" class="recent-card">
      <div class="recent-head">
        <strong>最近收支</strong>
        <button type="button" class="link-btn" @click="emit('open-module', 'finance/ledger')">
          查看全部 ›
        </button>
      </div>
      <div v-if="recentEntries.length" class="recent-list">
        <div v-for="e in recentEntries" :key="e.id" class="recent-row">
          <div class="recent-left">
            <span class="recent-icon">{{ e.entryType === 'TRANSFER' ? '⇄' : (e.categoryIcon || '💳') }}</span>
            <div>
              <div class="recent-name">
                {{ e.entryType === 'TRANSFER' ? `转账：${e.accountName} → ${e.toAccountName}` : (e.merchant || e.note || e.categoryName || '记账') }}
              </div>
              <div class="recent-meta">{{ e.categoryName || '转账' }} · {{ e.accountName }}</div>
            </div>
          </div>
          <div class="recent-right">
            <div
              class="recent-amt tnum"
              :class="{ income: e.entryType === 'INCOME', expense: e.entryType === 'EXPENSE' }"
            >
              {{ e.entryType === 'INCOME' ? '+' : e.entryType === 'EXPENSE' ? '-' : '' }}¥{{ formatMoney(e.amount) }}
            </div>
            <div class="recent-date tnum">{{ String(e.entryDate || '').slice(5) }}</div>
          </div>
        </div>
      </div>
      <div v-else class="recent-empty">
        暂无流水记录，点击上方「收支记账」或首页管家说一句“午饭花了32块”即可记账
      </div>
    </div>

    <!-- 定制模块显隐弹窗 -->
    <NModal v-model:show="showCustomize" preset="card" title="定制显示模块" style="width: min(460px, 94vw)">
      <div style="font-size: 12.5px; color: var(--ink-3); margin-bottom: 12px">
        关闭当前阶段不需要的功能，让界面保持清爽（数据不会被删除，随时可重新打开）。
      </div>
      <div class="cust-list">
        <div v-for="mod in allModules" :key="mod.key" class="cust-row">
          <div style="display: flex; align-items: center; gap: 10px">
            <span class="cust-icon" :style="{ background: mod.bg }">{{ mod.icon }}</span>
            <div>
              <div style="font-weight: 500; font-size: 13.5px">{{ mod.title }}</div>
              <div style="font-size: 12px; color: var(--ink-3)">{{ mod.desc }}</div>
            </div>
          </div>
          <NSwitch
            :value="!hiddenSet.has(mod.key)"
            size="small"
            @update:value="(v) => toggleModule(mod.key, v)"
          />
        </div>
      </div>
    </NModal>
  </div>
</template>

<style scoped>
.vault-wrap {
  max-width: 980px;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 20px;
}
.vault-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 12px;
}
.vault-title {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
  letter-spacing: -0.02em;
}
.vault-sub {
  margin: 4px 0 0;
  font-size: 13px;
  color: var(--ink-3);
}
.vault-section {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.vault-section-title {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ink-3);
  padding-left: 2px;
}
.vault-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}
@media (max-width: 900px) {
  .vault-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
.vault-card {
  border: 1px solid var(--line);
  background: var(--bg-surface);
  border-radius: 16px;
  padding: 16px;
  text-align: left;
  cursor: pointer;
  box-shadow: var(--shadow-card);
  transition: transform 0.14s ease, box-shadow 0.14s ease;
  display: flex;
  flex-direction: column;
  gap: 6px;
  color: inherit;
}
.vault-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 8px 24px rgba(15, 23, 42, 0.07);
}
.vault-icon {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 19px;
  margin-bottom: 4px;
}
.vault-card-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--ink-1);
}
.vault-card-desc {
  font-size: 12px;
  color: var(--ink-3);
}
.recent-card {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 16px;
  padding: 16px 18px;
  box-shadow: var(--shadow-card);
}
.recent-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
  font-size: 15px;
}
.link-btn {
  border: none;
  background: transparent;
  color: var(--brand);
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
}
.recent-list {
  display: flex;
  flex-direction: column;
}
.recent-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 10px 0;
  border-bottom: 1px solid var(--line);
}
.recent-row:last-child {
  border-bottom: none;
}
.recent-left {
  display: flex;
  align-items: center;
  gap: 12px;
}
.recent-icon {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: var(--bg-soft);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
}
.recent-name {
  font-size: 14px;
  font-weight: 500;
}
.recent-meta {
  font-size: 12px;
  color: var(--ink-3);
}
.recent-right {
  text-align: right;
}
.recent-amt {
  font-size: 15px;
  font-weight: 700;
}
.recent-amt.income { color: #0ea96e; }
.recent-amt.expense { color: #e03e3e; }
.recent-date {
  font-size: 11.5px;
  color: var(--ink-3);
}
.recent-empty {
  font-size: 13px;
  color: var(--ink-3);
  padding: 14px 0 4px;
}
.cust-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  max-height: 400px;
  overflow-y: auto;
}
.cust-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 6px 2px;
}
.cust-icon {
  width: 32px;
  height: 32px;
  border-radius: 9px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 15px;
}
</style>
