<script setup>
import { computed, ref } from 'vue'

const props = defineProps({
  thoughts: { type: Array, required: true },
  activeStatus: { type: String, default: 'PARKED' },
})

const emit = defineEmits(['create-thought', 'promote-thought', 'update-status', 'delete-thought', 'change-filter'])

const content = ref('')
const category = ref('IDEA')
const submitting = ref(false)

const categories = [
  { value: 'IDEA', label: '想法' },
  { value: 'WORK', label: '工作' },
  { value: 'LIFE', label: '生活' },
  { value: 'MOOD', label: '情绪' },
]

const filters = [
  { value: 'PARKED', label: '停车场' },
  { value: 'ALL', label: '全部' },
  { value: 'PROMOTED', label: '已提拔' },
  { value: 'DONE', label: '已处理' },
  { value: 'DROPPED', label: '已放下' },
]

const categoryLabelMap = {
  IDEA: '想法',
  WORK: '工作',
  LIFE: '生活',
  MOOD: '情绪',
}

const statusLabelMap = {
  PARKED: '暂存中',
  PROMOTED: '已转主线',
  DONE: '已处理',
  DROPPED: '已放下',
}

const parkedCountHint = computed(() => props.thoughts.length)

async function handleSubmit() {
  const text = content.value.trim()
  if (!text || submitting.value) return
  submitting.value = true
  try {
    await emit('create-thought', {
      content: text,
      category: category.value,
    })
    content.value = ''
  } finally {
    submitting.value = false
  }
}

function handleKeydown(e) {
  if ((e.metaKey || e.ctrlKey) && e.key === 'Enter') {
    e.preventDefault()
    handleSubmit()
  }
}

function formatTime(iso) {
  if (!iso) return ''
  const d = new Date(iso)
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getMonth() + 1}/${d.getDate()} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}
</script>

<template>
  <section class="surface-card panel" aria-label="思维倾倒箱">
    <div class="panel-header">
      <div>
        <h2 class="panel-title">思维倾倒箱 · 想法停车场</h2>
        <p class="panel-subtitle">冒出杂念或新点子先停在这里，不打断眼前主线</p>
      </div>
      <span class="status-chip">{{ parkedCountHint }} 条</span>
    </div>

    <div class="capture-box">
      <textarea
        id="thought-capture-input"
        v-model="content"
        class="textarea-field"
        placeholder="脑子里任何模糊想法、待办、焦虑或灵感，先丢进来（Ctrl/Cmd + Enter 存入）..."
        maxlength="1000"
        @keydown="handleKeydown"
      ></textarea>

      <div class="capture-footer">
        <div class="pill-group" role="radiogroup" aria-label="选择分类">
          <button
            v-for="cat in categories"
            :key="cat.value"
            type="button"
            class="pill-btn"
            :class="{ active: category === cat.value }"
            @click="category = cat.value"
          >
            {{ cat.label }}
          </button>
        </div>

        <button
          id="park-thought-btn"
          type="button"
          class="btn btn-warm"
          :disabled="!content.trim() || submitting"
          @click="handleSubmit"
        >
          停进停车场
        </button>
      </div>
    </div>

    <div class="filter-bar">
      <div class="pill-group">
        <button
          v-for="f in filters"
          :key="f.value"
          type="button"
          class="pill-btn"
          :class="{ active: activeStatus === f.value }"
          @click="emit('change-filter', f.value)"
        >
          {{ f.label }}
        </button>
      </div>
    </div>

    <div v-if="thoughts.length === 0" class="empty-state">
      当前列表空空如也。<br />
      脑子有新想法或烦心事时，随时先扔进来，不必立刻决定怎么做。
    </div>

    <div v-else class="thought-list">
      <article
        v-for="item in thoughts"
        :key="item.id"
        class="thought-card"
        :class="{ 'muted-card': item.status !== 'PARKED' }"
      >
        <div class="thought-top">
          <span class="badge" :class="`badge-${item.category}`">
            {{ categoryLabelMap[item.category] || item.category }}
          </span>
          <span class="status-chip">{{ statusLabelMap[item.status] || item.status }}</span>
        </div>

        <p class="thought-content">{{ item.content }}</p>

        <div class="thought-actions">
          <span class="thought-time">{{ formatTime(item.createdAt) }}</span>
          <div class="action-group">
            <button
              v-if="item.status === 'PARKED'"
              type="button"
              class="btn btn-ghost btn-xs"
              @click="emit('promote-thought', item.id)"
            >
              转为主线任务
            </button>
            <button
              v-if="item.status === 'PARKED'"
              type="button"
              class="btn btn-ghost btn-xs"
              @click="emit('update-status', { id: item.id, status: 'DROPPED' })"
            >
              放下
            </button>
            <button
              v-if="item.status !== 'PARKED'"
              type="button"
              class="btn btn-ghost btn-xs"
              @click="emit('update-status', { id: item.id, status: 'PARKED' })"
            >
              放回停车场
            </button>
            <button
              type="button"
              class="btn-text-danger"
              @click="emit('delete-thought', item.id)"
            >
              删除
            </button>
          </div>
        </div>
      </article>
    </div>
  </section>
</template>
