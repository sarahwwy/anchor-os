<script setup>
import { computed, reactive } from 'vue'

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
          <span class="tag tag-WORK">唯一核心主线</span>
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
        <button type="button" class="btn btn-default" @click="emit('open-goal-modal')">编辑主线</button>
      </div>
    </section>

    <!-- 阶段里程碑卡片网格 -->
    <div v-if="milestones.length === 0" class="card empty-box">暂无里程碑拆解数据。</div>
    <div v-else class="grid-2">
      <article
        v-for="m in milestones"
        :key="m.id"
        class="card p-card"
        style="display: flex; flex-direction: column; justify-content: space-between"
      >
        <div>
          <div class="flex-between" style="margin-bottom: 10px">
            <div class="flex-row" style="min-width: 0">
              <span class="tag tag-WORK tnum">{{ m.code }}</span>
              <h3 style="margin: 0; font-size: 15px; font-weight: 600">{{ m.title }}</h3>
            </div>
            <span v-if="m.dueLabel" class="muted tnum" style="font-size: 12px">{{ m.dueLabel }}</span>
          </div>

          <div class="flex-row" style="gap: 10px; margin-bottom: 14px">
            <div class="progress-track" style="flex: 1">
              <div class="progress-fill" :style="{ width: `${milestonePercent(m)}%` }"></div>
            </div>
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
                <button
                  type="button"
                  class="check-circle"
                  :class="{ done: s.done }"
                  aria-label="切换步骤完成状态"
                  @click="emit('toggle-step', s.id)"
                >
                  <svg v-if="s.done" width="11" height="11" viewBox="0 0 16 16" fill="none">
                    <path
                      d="M3.2 8.4L6.4 11.6L13 4.8"
                      stroke="currentColor"
                      stroke-width="2.3"
                      stroke-linecap="round"
                      stroke-linejoin="round"
                    />
                  </svg>
                </button>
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

              <button
                v-if="!s.done"
                type="button"
                class="btn btn-default btn-sm"
                style="flex-shrink: 0"
                @click="emit('push-step-today', s.id)"
              >
                推入今日
              </button>
            </div>
          </div>
        </div>

        <form
          style="display: flex; gap: 8px; padding-top: 12px; border-top: 1px solid var(--line)"
          @submit.prevent="submitStep(m.id)"
        >
          <input
            v-model="stepDrafts[m.id]"
            type="text"
            class="field field-filled"
            placeholder="+ 追加拆解步骤..."
            maxlength="220"
          />
          <button type="submit" class="btn btn-default btn-sm" :disabled="!(stepDrafts[m.id] || '').trim()">
            添加
          </button>
        </form>
      </article>
    </div>
  </div>
</template>
