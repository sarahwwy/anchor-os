<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { NButton, NCard, NCheckbox, NEmpty, NInput, NProgress, NTab, NTabs, NTag } from 'naive-ui'
import MindView from './MindView.vue'
import PipelineView from './PipelineView.vue'
import PersonalGoalsPanel from './PersonalGoalsPanel.vue'

const props = defineProps({
  goal: { type: Object, required: true },
  milestones: { type: Array, required: true },
  thoughts: { type: Array, default: () => [] },
  notes: { type: Array, default: () => [] },
  learningTopics: { type: Array, default: () => [] },
  jobs: { type: Array, default: () => [] },
  initialTab: { type: String, default: 'milestones' },
})

const emit = defineEmits([
  'open-goal-modal',
  'add-step',
  'toggle-step',
  'push-step-today',
  'create-thought',
  'evaluate-thought',
  'incubate-milestone',
  'promote-thought',
  'convert-thought-note',
  'update-thought-status',
  'delete-thought',
  'create-note',
  'update-note',
  'delete-note',
  'create-learning',
  'update-learning',
  'delete-learning',
  'create-job',
  'update-job',
  'update-job-stage',
  'push-job-today',
  'delete-job',
])

const activeTab = ref(props.initialTab || 'milestones')
watch(
  () => props.initialTab,
  (val) => {
    if (val) activeTab.value = val
  }
)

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

const parkedCount = computed(() => props.thoughts.filter((t) => t.status === 'PARKED').length)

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

    <!-- 思维与工作 4 大标签：阶段里程碑 / 并行目标 / 想法与学习 / 求职投递看板 -->
    <div class="flex-between">
      <NTabs v-model:value="activeTab" type="segment" size="small" style="width: 580px; max-width: 100%">
        <NTab name="milestones">阶段里程碑 ({{ milestones.length }})</NTab>
        <NTab name="goals">并行目标</NTab>
        <NTab name="mind">想法与学习 ({{ parkedCount }})</NTab>
        <NTab name="pipeline">求职投递看板 ({{ jobs.length }})</NTab>
      </NTabs>
    </div>

    <!-- Tab 1: 阶段里程碑 -->
    <template v-if="activeTab === 'milestones'">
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
    </template>

    <!-- Tab 2: 并行目标与子任务拆解 -->
    <PersonalGoalsPanel v-else-if="activeTab === 'goals'" />

    <!-- Tab 3: 想法孵化、知识沉淀与学习主题 -->
    <MindView
      v-else-if="activeTab === 'mind'"
      :thoughts="thoughts"
      :notes="notes"
      :learning-topics="learningTopics"
      @create-thought="(p) => emit('create-thought', p)"
      @evaluate-thought="(p) => emit('evaluate-thought', p)"
      @incubate-milestone="(id) => emit('incubate-milestone', id)"
      @promote-thought="(id) => emit('promote-thought', id)"
      @convert-thought-note="(id) => emit('convert-thought-note', id)"
      @update-thought-status="(p) => emit('update-thought-status', p)"
      @delete-thought="(id) => emit('delete-thought', id)"
      @create-note="(p) => emit('create-note', p)"
      @update-note="(p) => emit('update-note', p)"
      @delete-note="(id) => emit('delete-note', id)"
      @create-learning="(p) => emit('create-learning', p)"
      @update-learning="(p) => emit('update-learning', p)"
      @delete-learning="(id) => emit('delete-learning', id)"
    />

    <!-- Tab 4: 求职投递看板 -->
    <PipelineView
      v-else-if="activeTab === 'pipeline'"
      :jobs="jobs"
      @create-job="(p) => emit('create-job', p)"
      @update-job="(p) => emit('update-job', p)"
      @update-job-stage="(p) => emit('update-job-stage', p)"
      @push-job-today="(id) => emit('push-job-today', id)"
      @delete-job="(id) => emit('delete-job', id)"
    />
  </div>
</template>
