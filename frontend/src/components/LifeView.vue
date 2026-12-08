<script setup>
import { computed, ref } from 'vue'
import { NButton, NCard, NEmpty, NInput, NTag } from 'naive-ui'

const props = defineProps({
  habitMatrix: { type: Object, required: true },
})

const emit = defineEmits(['create-habit', 'toggle-habit', 'delete-habit'])

const newHabitName = ref('')

const dates = computed(() => props.habitMatrix?.dates || [])
const habits = computed(() => props.habitMatrix?.habits || [])

const totalChecks = computed(() =>
  habits.value.reduce((sum, h) => sum + (h.days || []).filter(Boolean).length, 0)
)
const maxChecks = computed(() => habits.value.length * Math.max(dates.value.length, 1))
const weeklyRate = computed(() =>
  habits.value.length === 0 ? 0 : Math.round((totalChecks.value / maxChecks.value) * 100)
)
const todayDoneCount = computed(
  () => habits.value.filter((h) => h.days?.[h.days.length - 1]).length
)

const weekdays = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']

function dayLabel(isoDate, idx) {
  if (idx === dates.value.length - 1) return '今天'
  const parts = String(isoDate).split('-').map(Number)
  if (parts.length !== 3) return isoDate
  const d = new Date(parts[0], parts[1] - 1, parts[2])
  return weekdays[d.getDay()]
}

function submitHabit() {
  const name = newHabitName.value.trim()
  if (!name) return
  emit('create-habit', { name, tag: '习惯', checkToday: true })
  newHabitName.value = ''
}
</script>

<template>
  <div class="section-stack">
    <!-- 生活基本盘概览 -->
    <div class="grid-3">
      <NCard :bordered="true" content-style="padding: 18px 20px;">
        <div class="muted" style="font-size: 12.5px; margin-bottom: 4px">今日基本盘</div>
        <div class="tnum" style="font-size: 24px; font-weight: 600; color: var(--ok-ink)">
          {{ todayDoneCount }} / {{ habits.length }}
        </div>
        <div class="muted" style="font-size: 12px; margin-top: 4px">稳住作息与水分，为主线保留精力</div>
      </NCard>

      <NCard :bordered="true" content-style="padding: 18px 20px;">
        <div class="muted" style="font-size: 12.5px; margin-bottom: 4px">近 7 天完成率</div>
        <div class="tnum" style="font-size: 24px; font-weight: 600">{{ weeklyRate }}%</div>
        <div class="muted" style="font-size: 12px; margin-top: 4px">累计温和打卡 {{ totalChecks }} 次</div>
      </NCard>

      <NCard :bordered="true" content-style="padding: 18px 20px;">
        <div class="muted" style="font-size: 12.5px; margin-bottom: 4px">基本盘原则</div>
        <div style="font-size: 15px; font-weight: 600; margin-top: 4px">生活是燃料，不是额外 KPI</div>
        <div class="secondary" style="font-size: 12.5px; margin-top: 4px">
          不追求全勤完美，能稳住 60%+ 就足以支撑主线长跑
        </div>
      </NCard>
    </div>

    <!-- 7 天轻量习惯打卡矩阵 -->
    <NCard :bordered="true" content-style="padding: 20px;">
      <div class="flex-between" style="margin-bottom: 16px">
        <div>
          <h3 style="margin: 0; font-size: 15.5px; font-weight: 600">7 天轻量习惯矩阵</h3>
          <p class="muted" style="margin: 2px 0 0; font-size: 12.5px">点击任意格位切换打卡状态</p>
        </div>

        <div class="flex-row">
          <NInput
            v-model:value="newHabitName"
            size="small"
            maxlength="40"
            placeholder="+ 添加轻量习惯"
            style="width: 190px"
            @keyup.enter="submitHabit"
          />
          <NButton size="small" :disabled="!newHabitName.trim()" @click="submitHabit">添加</NButton>
        </div>
      </div>

      <NEmpty v-if="habits.length === 0" description="还没有习惯项，在右上角添加一个吧" style="padding: 20px 0" />
      <div v-else class="data-table-wrap">
        <table class="data-table">
          <thead>
            <tr>
              <th>习惯项</th>
              <th
                v-for="(iso, idx) in dates"
                :key="iso"
                style="text-align: center"
                :style="{ color: idx === dates.length - 1 ? 'var(--brand-ink)' : 'var(--ink-3)' }"
              >
                {{ dayLabel(iso, idx) }}
              </th>
              <th style="text-align: right">本周</th>
              <th style="text-align: right">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="h in habits" :key="h.id">
              <td>
                <div class="flex-row">
                  <NTag size="small" type="success" :bordered="false">{{ h.tag }}</NTag>
                  <span style="font-weight: 500; font-size: 14px">{{ h.name }}</span>
                </div>
              </td>
              <td v-for="(done, idx) in h.days" :key="`${h.id}-${idx}`" style="text-align: center">
                <button
                  type="button"
                  :aria-label="`${h.name} ${dates[idx]} ${done ? '已完成' : '未完成'}`"
                  :style="{
                    width: '28px',
                    height: '28px',
                    borderRadius: '8px',
                    display: 'inline-flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    border: '1px solid ' + (done ? 'var(--ok)' : 'var(--line)'),
                    background: done ? 'var(--ok)' : 'var(--bg-canvas)',
                    color: done ? '#ffffff' : 'var(--ink-3)',
                  }"
                  @click="emit('toggle-habit', { habitId: h.id, date: dates[idx] })"
                >
                  {{ done ? '✓' : '' }}
                </button>
              </td>
              <td class="tnum secondary" style="text-align: right; font-weight: 500">
                {{ h.days.filter(Boolean).length }}/{{ dates.length }}
              </td>
              <td style="text-align: right">
                <NButton size="tiny" quaternary @click="emit('delete-habit', h.id)">删除</NButton>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </NCard>
  </div>
</template>
