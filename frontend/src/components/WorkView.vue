<script setup>
import { computed, reactive } from 'vue'
import { NButton, NCard, NCheckbox, NEmpty, NInput, NProgress, NTag } from 'naive-ui'

const props = defineProps({
  goal: { type: Object, required: true },
  milestones: { type: Array, required: true },
})

const emit = defineEmits(['open-goal-modal', 'add-step', 'toggle-step', 'push-step-today'])

const stepDrafts = reactive({})

const totalStats = computed(() => {
  let total = 0
  let done = 0
  for (const m of props.milestones) {
    for (const s of m.steps || []) {
      total++
      if (s.done) done++
    }
  }
  return { total, done, pct: total === 0 ? 0 : Math.round((done / total) * 100) }
})

function milestonePercent(m) {
  const steps = m.steps || []
  if (!steps.length) return 0
  return Math.round((steps.filter((s) => s.done).length / steps.length) * 100)
}

function submitStep(milestoneId) {
  const text = (stepDrafts[milestoneId] || '').trim()
  if (!text) return
  emit('add-step', { milestoneId, text })
  stepDrafts[milestoneId] = ''
}
</script>

<template>
  <div class="section-stack">
    <!-- 主线摘要卡 -->
    <section class="panel-soft p-banner flex-between">
      <div style="flex: 1; min-width: 240px">
        <div class="flex-row" style="margin-bottom: 6px">
          <NTag size="small" type="info" :bordered="false">唯一核心主线</NTag>
          <span class="muted tnum" style="font-size: 12.5px">
            {{ goal.startDate || '' }}
            <template v-if="goal.targetDate"> 至 {{ goal.targetDate }}</template>
          </span>
        </div>
        <h2 style="margin: 0 0 6px; font-size: 20px; font-weight: 600">{{ goal.title }}</h2>
        <p class="secondary" style="margin: 0; font-size: 13.5px">{{ goal.description }}</p>
      </div>

      <div class="flex-row" style="gap: 18px; flex-shrink: 0">
        <div class="tnum" style="text-align: right">
          <div style="font-size: 24px; font-weight: 600; line-height: 1; color: var(--brand)">
            {{ totalStats.pct }}%
          </div>
          <div class="muted" style="font-size: 12px; margin-top: 4px">
            已完成 {{ totalStats.done }}/{{ totalStats.total }} 步
          </div>
        </div>
        <NButton @click="emit('open-goal-modal')">编辑主线</NButton>
      </div>
    </section>

    <!-- 阶段里程碑卡片网格 -->
    <NCard v-if="milestones.length === 0">
      <NEmpty description="暂无里程碑拆解数据" />
    </NCard>
    <div v-else class="grid-2">
      <NCard
        v-for="m in milestones"
        :key="m.id"
        :bordered="true"
        content-style="padding: 20px; display: flex; flex-direction: column; justify-content: space-between; height: 100%;"
      >
        <div>
          <div class="flex-between" style="margin-bottom: 10px">
            <div class="flex-row" style="min-width: 0">
              <NTag size="small" type="info" :bordered="false" class="tnum">{{ m.code }}</NTag>
              <h3 style="margin: 0; font-size: 15px; font-weight: 600">{{ m.title }}</h3>
            </div>
            <span v-if="m.dueLabel" class="muted tnum" style="font-size: 12px">{{ m.dueLabel }}</span>
          </div>

          <div class="flex-row" style="gap: 10px; margin-bottom: 14px">
            <NProgress
              type="line"
              :percentage="milestonePercent(m)"
              :show-indicator="false"
              :height="6"
              style="flex: 1"
            />
            <span class="muted tnum" style="font-size: 12px">
              {{ (m.steps || []).filter((s) => s.done).length }}/{{ (m.steps || []).length }}
            </span>
          </div>

          <div style="display: flex; flex-direction: column; gap: 6px; margin-bottom: 16px">
            <div
              v-for="s in m.steps || []"
              :key="s.id"
              class="row-item"
              style="padding: 8px 10px; display: flex; align-items: flex-start; justify-content: space-between; gap: 10px"
            >
              <div style="display: flex; align-items: flex-start; gap: 10px; min-width: 0">
                <NCheckbox
                  :checked="s.done"
                  style="margin-top: 2px"
                  @update:checked="emit('toggle-step', s.id)"
                />
                <span
                  :style="{
                    fontSize: '13.5px',
                    textDecoration: s.done ? 'line-through' : 'none',
                    color: s.done ? 'var(--ink-3)' : 'var(--ink-1)',
                  }"
                >
                  {{ s.text }}
                </span>
              </div>

              <NButton v-if="!s.done" size="tiny" style="flex-shrink: 0" @click="emit('push-step-today', s.id)">
                推入今日
              </NButton>
            </div>
          </div>
        </div>

        <div style="display: flex; gap: 8px; padding-top: 12px; border-top: 1px solid var(--line)">
          <NInput
            v-model:value="stepDrafts[m.id]"
            size="small"
            maxlength="220"
            placeholder="+ 追加拆解步骤..."
            @keyup.enter="submitStep(m.id)"
          />
          <NButton size="small" :disabled="!(stepDrafts[m.id] || '').trim()" @click="submitStep(m.id)">
            添加
          </NButton>
        </div>
      </NCard>
    </div>
  </div>
</template>
