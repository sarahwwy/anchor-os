<script setup>
import { computed, ref } from 'vue'

const props = defineProps({
  tasks: { type: Array, required: true },
  loading: { type: Boolean, default: false },
})

const emit = defineEmits(['create-task', 'toggle-task', 'delete-task'])

const newTitle = ref('')
const newNotes = ref('')
const showNotes = ref(false)
const submitting = ref(false)

const totalCount = computed(() => props.tasks.length)
const doneCount = computed(() => props.tasks.filter((t) => t.status === 'DONE').length)
const todoCount = computed(() => totalCount.value - doneCount.value)
const progressPercent = computed(() =>
  totalCount.value === 0 ? 0 : Math.round((doneCount.value / totalCount.value) * 100)
)

async function handleAdd() {
  const title = newTitle.value.trim()
  if (!title || submitting.value) return
  submitting.value = true
  try {
    await emit('create-task', {
      title,
      notes: newNotes.value.trim(),
    })
    newTitle.value = ''
    newNotes.value = ''
    showNotes.value = false
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <section class="surface-card panel" aria-label="今日聚焦任务">
    <div class="panel-header">
      <div>
        <h2 class="panel-title">今日聚焦 · 主线行动</h2>
        <p class="panel-subtitle">每天只锁定 1~3 件小而具体的动作，做完就算赢</p>
      </div>
      <span class="anchor-label">{{ doneCount }} / {{ totalCount }} 已完成</span>
    </div>

    <div class="progress-track" role="progressbar" :aria-valuenow="progressPercent" aria-valuemin="0" aria-valuemax="100">
      <div class="progress-fill" :style="{ width: `${progressPercent}%` }"></div>
    </div>

    <div v-if="todoCount > 3" class="nudge-banner">
      今天待办已经超过 3 件了——先挑最轻的一件做完，其余不急的想法可以放进右侧「想法停车场」。
    </div>

    <form class="task-form" @submit.prevent="handleAdd">
      <div class="task-form-row">
        <input
          id="focus-task-input"
          v-model="newTitle"
          type="text"
          class="input-field"
          placeholder="写一件今天能落地的最小主线动作（回车添加）"
          maxlength="200"
        />
        <button id="add-task-btn" type="submit" class="btn btn-primary" :disabled="!newTitle.trim() || submitting">
          添加
        </button>
      </div>
      <div v-if="showNotes">
        <input
          v-model="newNotes"
          type="text"
          class="input-field"
          placeholder="可选：补充一句完成标准或提醒（例如：只改完 1 个项目经历）"
          maxlength="500"
        />
      </div>
      <div style="display: flex; justify-content: flex-end">
        <button type="button" class="btn-xs" style="color: var(--text-muted)" @click="showNotes = !showNotes">
          {{ showNotes ? '收起备注' : '+ 添加一句完成标准' }}
        </button>
      </div>
    </form>

    <div v-if="loading && tasks.length === 0" class="empty-state">正在加载今日任务...</div>

    <div v-else-if="tasks.length === 0" class="empty-state">
      今天还没有安排聚焦动作。<br />
      可以从上方写一件 15 分钟就能开始的小事，或从右侧倾倒箱提拔一条进来。
    </div>

    <div v-else class="task-list">
      <article
        v-for="task in tasks"
        :key="task.id"
        class="task-item"
        :class="{ done: task.status === 'DONE' }"
      >
        <button
          type="button"
          class="check-btn"
          :class="{ checked: task.status === 'DONE' }"
          :aria-label="task.status === 'DONE' ? '标记为未完成' : '标记为已完成'"
          @click="emit('toggle-task', task.id)"
        >
          <svg v-if="task.status === 'DONE'" width="13" height="13" viewBox="0 0 16 16" fill="none">
            <path d="M3.2 8.4L6.4 11.6L13 4.8" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" />
          </svg>
        </button>

        <div class="task-body">
          <div class="task-title">{{ task.title }}</div>
          <div v-if="task.notes" class="task-notes">{{ task.notes }}</div>
          <span v-if="task.sourceThoughtId" class="origin-tag">来自思维倾倒箱</span>
        </div>

        <button type="button" class="btn-text-danger" @click="emit('delete-task', task.id)">
          删除
        </button>
      </article>
    </div>
  </section>
</template>
