<script setup>
import { computed, ref } from 'vue'

const props = defineProps({
  thoughts: { type: Array, required: true },
  notes: { type: Array, required: true },
})

const emit = defineEmits([
  'create-thought',
  'promote-thought',
  'convert-thought-note',
  'update-thought-status',
  'delete-thought',
  'create-note',
  'update-note',
  'delete-note',
])

const subTab = ref('inbox')
const statusFilter = ref('PARKED')
const catFilter = ref('ALL')
const searchQuery = ref('')

const draftContent = ref('')
const draftCat = ref('IDEA')

// Native <dialog> ref for Knowledge Note editor
const noteDialogRef = ref(null)
const noteForm = ref({ id: null, title: '', tag: '知识沉淀', content: '' })

const categories = [
  { value: 'IDEA', label: '想法' },
  { value: 'WORK', label: '工作' },
  { value: 'LIFE', label: '生活' },
  { value: 'MOOD', label: '情绪' },
]

const statusTabs = [
  { value: 'PARKED', label: '暂存中' },
  { value: 'ALL', label: '全部' },
  { value: 'PROMOTED', label: '已转任务' },
  { value: 'NOTED', label: '已沉淀' },
  { value: 'DROPPED', label: '已放下' },
]

const statusLabels = {
  PARKED: '暂存中',
  PROMOTED: '已转任务',
  NOTED: '已转知识卡',
  DONE: '已处理',
  DROPPED: '已放下',
}

const parkedCount = computed(() => props.thoughts.filter((t) => t.status === 'PARKED').length)

const filteredThoughts = computed(() => {
  const q = searchQuery.value.trim().toLowerCase()
  return props.thoughts.filter((th) => {
    if (statusFilter.value !== 'ALL' && th.status !== statusFilter.value) return false
    if (catFilter.value !== 'ALL' && th.category !== catFilter.value) return false
    if (q && !th.content.toLowerCase().includes(q)) return false
    return true
  })
})

function catLabel(c) {
  return { IDEA: '想法', WORK: '工作', LIFE: '生活', MOOD: '情绪' }[c] || c
}

function formatTime(iso) {
  if (!iso) return ''
  const d = new Date(iso)
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getMonth() + 1}/${d.getDate()} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}

function submitThought() {
  const content = draftContent.value.trim()
  if (!content) return
  emit('create-thought', { content, category: draftCat.value })
  draftContent.value = ''
}

function openNoteModal(note = null) {
  noteForm.value = note
    ? { id: note.id, title: note.title, tag: note.tag || '知识沉淀', content: note.content || '' }
    : { id: null, title: '', tag: '知识沉淀', content: '' }
  noteDialogRef.value?.showModal()
}

function closeNoteModal() {
  noteDialogRef.value?.close()
}

function saveNote() {
  if (!noteForm.value.title.trim()) return
  const payload = {
    title: noteForm.value.title.trim(),
    tag: noteForm.value.tag.trim() || '知识沉淀',
    content: noteForm.value.content.trim(),
  }
  if (noteForm.value.id) {
    emit('update-note', { id: noteForm.value.id, ...payload })
  } else {
    emit('create-note', payload)
  }
  closeNoteModal()
}

function removeNote() {
  if (!noteForm.value.id) return
  emit('delete-note', noteForm.value.id)
  closeNoteModal()
}
</script>

<template>
  <div class="section-stack">
    <div class="flex-between">
      <div class="seg-bar">
        <button type="button" class="seg-item" :class="{ active: subTab === 'inbox' }" @click="subTab = 'inbox'">
          想法停车场 ({{ parkedCount }})
        </button>
        <button type="button" class="seg-item" :class="{ active: subTab === 'notes' }" @click="subTab = 'notes'">
          知识沉淀卡 ({{ notes.length }})
        </button>
      </div>
      <button v-if="subTab === 'notes'" type="button" class="btn btn-primary btn-sm" @click="openNoteModal(null)">
        + 新建知识卡
      </button>
    </div>

    <!-- 分页 1：想法停车场 -->
    <section v-if="subTab === 'inbox'" class="card p-card" style="display: flex; flex-direction: column; gap: 16px">
      <div style="padding-bottom: 16px; border-bottom: 1px solid var(--line)">
        <textarea
          v-model="draftContent"
          rows="2"
          class="field field-filled"
          placeholder="把脑海里一闪而过的点子、任务或情绪记录下来..."
          maxlength="1000"
        ></textarea>
        <div class="flex-between" style="margin-top: 10px">
          <div class="flex-row" style="gap: 6px">
            <button
              v-for="c in categories"
              :key="c.value"
              type="button"
              class="chip"
              :class="{ active: draftCat === c.value }"
              @click="draftCat = c.value"
            >
              {{ c.label }}
            </button>
          </div>
          <button type="button" class="btn btn-primary btn-sm" :disabled="!draftContent.trim()" @click="submitThought">
            存入停车场
          </button>
        </div>
      </div>

      <div class="flex-between">
        <div class="flex-row" style="gap: 6px">
          <button
            v-for="st in statusTabs"
            :key="st.value"
            type="button"
            class="chip"
            :class="{ active: statusFilter === st.value }"
            @click="statusFilter = st.value"
          >
            {{ st.label }}
          </button>
        </div>

        <div class="flex-row">
          <select v-model="catFilter" class="field" style="width: auto; padding: 6px 10px; font-size: 12.5px">
            <option value="ALL">全部分类</option>
            <option value="IDEA">想法</option>
            <option value="WORK">工作</option>
            <option value="LIFE">生活</option>
            <option value="MOOD">情绪</option>
          </select>
          <input
            v-model="searchQuery"
            type="search"
            class="field field-filled"
            style="width: 180px; padding: 6px 10px; font-size: 12.5px"
            placeholder="搜索内容..."
          />
        </div>
      </div>

      <div v-if="filteredThoughts.length === 0" class="empty-box">当前筛选条件下没有记录。</div>
      <div v-else class="grid-2">
        <article
          v-for="th in filteredThoughts"
          :key="th.id"
          class="panel-soft"
          :style="{
            padding: '16px',
            display: 'flex',
            flexDirection: 'column',
            justifyContent: 'space-between',
            gap: '12px',
            opacity: th.status === 'PARKED' ? 1 : 0.78,
          }"
        >
          <div>
            <div class="flex-between" style="margin-bottom: 8px">
              <span class="tag" :class="`tag-${th.category}`">{{ catLabel(th.category) }}</span>
              <span class="muted" style="font-size: 12px">
                {{ statusLabels[th.status] || th.status }} · {{ formatTime(th.createdAt) }}
              </span>
            </div>
            <p style="margin: 0; font-size: 14px; line-height: 1.58; white-space: pre-wrap">{{ th.content }}</p>
          </div>

          <div
            class="flex-row"
            style="justify-content: flex-end; gap: 6px; padding-top: 10px; border-top: 1px solid var(--line)"
          >
            <template v-if="th.status === 'PARKED'">
              <button type="button" class="btn btn-default btn-sm" @click="emit('promote-thought', th.id)">
                转今日任务
              </button>
              <button type="button" class="btn btn-default btn-sm" @click="emit('convert-thought-note', th.id)">
                沉淀卡片
              </button>
              <button
                type="button"
                class="btn btn-ghost btn-sm"
                @click="emit('update-thought-status', { id: th.id, status: 'DROPPED' })"
              >
                放下
              </button>
            </template>
            <button
              v-else
              type="button"
              class="btn btn-default btn-sm"
              @click="emit('update-thought-status', { id: th.id, status: 'PARKED' })"
            >
              放回暂存
            </button>
            <button type="button" class="btn btn-ghost btn-sm btn-danger-text" @click="emit('delete-thought', th.id)">
              删除
            </button>
          </div>
        </article>
      </div>
    </section>

    <!-- 分页 2：知识沉淀卡片 -->
    <div v-else>
      <div v-if="notes.length === 0" class="card empty-box">
        还没有知识沉淀卡片，可点击右上角新建，或从想法停车场一键沉淀。
      </div>
      <div v-else class="grid-3">
        <article
          v-for="n in notes"
          :key="n.id"
          class="card p-card"
          style="cursor: pointer; display: flex; flex-direction: column; justify-content: space-between; gap: 12px"
          @click="openNoteModal(n)"
        >
          <div>
            <div class="flex-between" style="margin-bottom: 10px">
              <span class="tag tag-WORK">{{ n.tag }}</span>
              <span class="muted" style="font-size: 12px">{{ formatTime(n.updatedAt) }}</span>
            </div>
            <h3 style="margin: 0 0 8px; font-size: 15px; font-weight: 600">{{ n.title }}</h3>
            <p
              class="secondary"
              style="
                margin: 0;
                font-size: 13px;
                line-height: 1.6;
                white-space: pre-line;
                display: -webkit-box;
                -webkit-line-clamp: 5;
                -webkit-box-orient: vertical;
                overflow: hidden;
              "
            >
              {{ n.content }}
            </p>
          </div>
          <div style="font-size: 12.5px; padding-top: 10px; border-top: 1px solid var(--line); color: var(--brand-ink)">
            查看与编辑 →
          </div>
        </article>
      </div>
    </div>

    <!-- 知识卡片原生弹窗 -->
    <dialog ref="noteDialogRef" class="aos-modal" closedby="any" aria-labelledby="note-modal-title">
      <form class="modal-body" @submit.prevent="saveNote">
        <div class="modal-head">
          <h1 id="note-modal-title" class="modal-title">{{ noteForm.id ? '编辑知识卡片' : '新建知识卡片' }}</h1>
          <button type="button" class="btn btn-ghost btn-sm" aria-label="关闭" @click="closeNoteModal">✕</button>
        </div>

        <div class="grid-2" style="grid-template-columns: 2fr 1fr; margin-bottom: 14px">
          <div>
            <label for="note-title-input" class="field-label">标题</label>
            <input
              id="note-title-input"
              v-model="noteForm.title"
              type="text"
              required
              maxlength="120"
              class="field"
              placeholder="卡片标题..."
            />
          </div>
          <div>
            <label for="note-tag-input" class="field-label">标签</label>
            <input id="note-tag-input" v-model="noteForm.tag" type="text" maxlength="40" class="field" />
          </div>
        </div>

        <div>
          <label for="note-content-input" class="field-label">正文内容</label>
          <textarea
            id="note-content-input"
            v-model="noteForm.content"
            rows="7"
            maxlength="4000"
            class="field"
            placeholder="记录可复用的结构化要点..."
          ></textarea>
        </div>

        <div class="flex-between" style="margin-top: 16px">
          <button v-if="noteForm.id" type="button" class="btn btn-ghost btn-sm btn-danger-text" @click="removeNote">
            删除卡片
          </button>
          <span v-else></span>
          <div class="flex-row">
            <button type="button" class="btn btn-default" @click="closeNoteModal">取消</button>
            <button type="submit" class="btn btn-primary">保存</button>
          </div>
        </div>
      </form>
    </dialog>
  </div>
</template>
