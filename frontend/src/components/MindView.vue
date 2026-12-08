<script setup>
import { computed, ref } from 'vue'
import { NButton, NCard, NEmpty, NInput, NModal, NSelect, NTabPane, NTabs, NTag } from 'naive-ui'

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

const showNoteModal = ref(false)
const noteForm = ref({ id: null, title: '', tag: '知识沉淀', content: '' })

const categories = [
  { value: 'IDEA', label: '想法' },
  { value: 'WORK', label: '工作' },
  { value: 'LIFE', label: '生活' },
  { value: 'MOOD', label: '情绪' },
]

const catSelectOptions = [
  { value: 'ALL', label: '全部分类' },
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

function catTagType(c) {
  return { IDEA: 'warning', WORK: 'info', LIFE: 'success', MOOD: 'error' }[c] || 'default'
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
  showNoteModal.value = true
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
  showNoteModal.value = false
}

function removeNote() {
  if (!noteForm.value.id) return
  emit('delete-note', noteForm.value.id)
  showNoteModal.value = false
}
</script>

<template>
  <div class="section-stack">
    <div class="flex-between">
      <NTabs v-model:value="subTab" type="segment" size="small" style="width: 300px">
        <NTabPane name="inbox" :tab="`想法停车场 (${parkedCount})`" />
        <NTabPane name="notes" :tab="`知识沉淀卡 (${notes.length})`" />
      </NTabs>
      <NButton v-if="subTab === 'notes'" type="primary" size="small" @click="openNoteModal(null)">
        + 新建知识卡
      </NButton>
    </div>

    <!-- 分页 1：想法停车场 -->
    <NCard v-if="subTab === 'inbox'" :bordered="true" content-style="padding: 20px; display: flex; flex-direction: column; gap: 16px;">
      <div style="padding-bottom: 16px; border-bottom: 1px solid var(--line)">
        <NInput
          v-model:value="draftContent"
          type="textarea"
          :rows="2"
          maxlength="1000"
          placeholder="把脑海里一闪而过的点子、任务或情绪记录下来..."
        />
        <div class="flex-between" style="margin-top: 10px">
          <div class="flex-row" style="gap: 6px">
            <NTag
              v-for="c in categories"
              :key="c.value"
              size="small"
              checkable
              :checked="draftCat === c.value"
              @update:checked="draftCat = c.value"
            >
              {{ c.label }}
            </NTag>
          </div>
          <NButton type="primary" size="small" :disabled="!draftContent.trim()" @click="submitThought">
            存入停车场
          </NButton>
        </div>
      </div>

      <div class="flex-between">
        <div class="flex-row" style="gap: 6px">
          <NTag
            v-for="st in statusTabs"
            :key="st.value"
            size="small"
            checkable
            :checked="statusFilter === st.value"
            @update:checked="statusFilter = st.value"
          >
            {{ st.label }}
          </NTag>
        </div>

        <div class="flex-row">
          <NSelect v-model:value="catFilter" size="small" :options="catSelectOptions" style="width: 112px" />
          <NInput
            v-model:value="searchQuery"
            size="small"
            clearable
            placeholder="搜索内容..."
            style="width: 180px"
          />
        </div>
      </div>

      <NEmpty v-if="filteredThoughts.length === 0" description="当前筛选条件下没有记录" style="padding: 20px 0" />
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
              <NTag size="small" :type="catTagType(th.category)" :bordered="false">
                {{ catLabel(th.category) }}
              </NTag>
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
              <NButton size="tiny" @click="emit('promote-thought', th.id)">转今日任务</NButton>
              <NButton size="tiny" @click="emit('convert-thought-note', th.id)">沉淀卡片</NButton>
              <NButton
                size="tiny"
                quaternary
                @click="emit('update-thought-status', { id: th.id, status: 'DROPPED' })"
              >
                放下
              </NButton>
            </template>
            <NButton
              v-else
              size="tiny"
              @click="emit('update-thought-status', { id: th.id, status: 'PARKED' })"
            >
              放回暂存
            </NButton>
            <NButton size="tiny" quaternary type="error" @click="emit('delete-thought', th.id)">删除</NButton>
          </div>
        </article>
      </div>
    </NCard>

    <!-- 分页 2：知识沉淀卡片 -->
    <div v-else>
      <NCard v-if="notes.length === 0">
        <NEmpty description="还没有知识沉淀卡片，可点击右上角新建，或从想法停车场一键沉淀" />
      </NCard>
      <div v-else class="grid-3">
        <NCard
          v-for="n in notes"
          :key="n.id"
          hoverable
          style="cursor: pointer"
          content-style="padding: 18px 20px; display: flex; flex-direction: column; justify-content: space-between; gap: 12px; height: 100%;"
          @click="openNoteModal(n)"
        >
          <div>
            <div class="flex-between" style="margin-bottom: 10px">
              <NTag size="small" type="info" :bordered="false">{{ n.tag }}</NTag>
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
        </NCard>
      </div>
    </div>

    <!-- 知识卡片编辑弹窗 (Naive UI NModal) -->
    <NModal
      v-model:show="showNoteModal"
      preset="card"
      :title="noteForm.id ? '编辑知识卡片' : '新建知识卡片'"
      style="width: min(560px, 94vw)"
    >
      <div style="display: flex; flex-direction: column; gap: 14px">
        <div class="grid-2" style="grid-template-columns: 2fr 1fr">
          <div>
            <label class="field-label">标题</label>
            <NInput v-model:value="noteForm.title" maxlength="120" placeholder="卡片标题..." />
          </div>
          <div>
            <label class="field-label">标签</label>
            <NInput v-model:value="noteForm.tag" maxlength="40" placeholder="Java 面试" />
          </div>
        </div>
        <div>
          <label class="field-label">正文内容</label>
          <NInput
            v-model:value="noteForm.content"
            type="textarea"
            :rows="7"
            maxlength="4000"
            placeholder="记录可复用的结构化要点..."
          />
        </div>
        <div class="flex-between" style="margin-top: 4px">
          <NButton v-if="noteForm.id" quaternary type="error" size="small" @click="removeNote">删除卡片</NButton>
          <span v-else></span>
          <div class="flex-row">
            <NButton @click="showNoteModal = false">取消</NButton>
            <NButton type="primary" :disabled="!noteForm.title.trim()" @click="saveNote">保存</NButton>
          </div>
        </div>
      </div>
    </NModal>
  </div>
</template>
