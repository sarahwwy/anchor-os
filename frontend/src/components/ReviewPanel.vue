<script setup>
import { ref, watch } from 'vue'

const props = defineProps({
  todayReview: { type: Object, default: null },
  recentReviews: { type: Array, required: true },
})

const emit = defineEmits(['save-review'])

const energyOptions = [
  { level: 1, label: '1 · 很疲惫' },
  { level: 2, label: '2 · 有点乱' },
  { level: 3, label: '3 · 平稳' },
  { level: 4, label: '4 · 较专注' },
  { level: 5, label: '5 · 状态很好' },
]

const energyLevel = ref(3)
const progressNote = ref('')
const distractionNote = ref('')
const saving = ref(false)

watch(
  () => props.todayReview,
  (val) => {
    if (val) {
      energyLevel.value = val.energyLevel ?? 3
      progressNote.value = val.progressNote ?? ''
      distractionNote.value = val.distractionNote ?? ''
    }
  },
  { immediate: true }
)

async function handleSave() {
  saving.value = true
  try {
    await emit('save-review', {
      energyLevel: energyLevel.value,
      progressNote: progressNote.value,
      distractionNote: distractionNote.value,
    })
  } finally {
    saving.value = false
  }
}

function energyLabel(level) {
  return energyOptions.find((e) => e.level === level)?.label || `${level} / 5`
}
</script>

<template>
  <div style="display: flex; flex-direction: column; gap: 24px">
    <section class="surface-card panel" aria-label="今日极简复盘">
      <div class="panel-header">
        <div>
          <h2 class="panel-title">今日极简复盘</h2>
          <p class="panel-subtitle">花 2 分钟诚实记录：看见微小的推进，也看见岔路，不苛责自己</p>
        </div>
        <button id="save-review-btn" type="button" class="btn btn-primary" :disabled="saving" @click="handleSave">
          {{ saving ? '保存中...' : '保存今日复盘' }}
        </button>
      </div>

      <div>
        <span class="field-label">今天整体精力与心态</span>
        <div class="energy-picker">
          <button
            v-for="opt in energyOptions"
            :key="opt.level"
            type="button"
            class="energy-option"
            :class="{ selected: energyLevel === opt.level }"
            @click="energyLevel = opt.level"
          >
            {{ opt.label }}
          </button>
        </div>
      </div>

      <div class="review-grid">
        <div>
          <label for="review-progress" class="field-label">
            今天推进了什么
            <span class="field-hint">哪怕只有 10 分钟也算</span>
          </label>
          <textarea
            id="review-progress"
            v-model="progressNote"
            class="textarea-field"
            style="min-height: 130px"
            placeholder="例如：改好了简历的第一个核心项目，投出了 3 份匹配度高的 Java 岗位..."
            maxlength="1000"
          ></textarea>
        </div>

        <div>
          <label for="review-distraction" class="field-label">
            今天被什么岔路拉走了
            <span class="field-hint">记录模式，下次更快刹车</span>
          </label>
          <textarea
            id="review-distraction"
            v-model="distractionNote"
            class="textarea-field"
            style="min-height: 130px"
            placeholder="例如：下午刷了一小时转行帖子越看越焦虑，后来把念头放进停车场停住了..."
            maxlength="1000"
          ></textarea>
        </div>
      </div>
    </section>

    <section class="surface-card panel" aria-label="近期复盘时间轴">
      <div class="panel-header" style="margin-bottom: 8px">
        <div>
          <h2 class="panel-title">近期足迹（最近 14 天）</h2>
          <p class="panel-subtitle">把“感觉什么都没干”的错觉，变成看得见的积累</p>
        </div>
      </div>

      <div v-if="recentReviews.length === 0" class="empty-state">
        还没有历史复盘记录。写下今天的几句话，就是第一条足迹。
      </div>

      <div v-else class="timeline-list">
        <article v-for="rev in recentReviews" :key="rev.id" class="timeline-card">
          <div class="timeline-head">
            <span class="timeline-date">{{ rev.reviewDate }}</span>
            <span class="anchor-label">{{ energyLabel(rev.energyLevel) }}</span>
          </div>
          <div class="timeline-cols">
            <div>
              <div class="timeline-col-label">推进记录</div>
              <p class="timeline-col-text">{{ rev.progressNote || '（未填写）' }}</p>
            </div>
            <div>
              <div class="timeline-col-label">岔路觉察</div>
              <p class="timeline-col-text">{{ rev.distractionNote || '（未填写）' }}</p>
            </div>
          </div>
        </article>
      </div>
    </section>
  </div>
</template>
