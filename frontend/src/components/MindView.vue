<script setup>
import { computed, ref } from 'vue'
import {
  NButton,
  NCard,
  NEmpty,
  NInput,
  NModal,
  NProgress,
  NSelect,
  NSlider,
  NTab,
  NTabs,
  NTag,
} from 'naive-ui'

const props = defineProps({
  thoughts: { type: Array, required: true },
  notes: { type: Array, required: true },
  learningTopics: { type: Array, required: true },
})

const emit = defineEmits([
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
])

const subTab = ref('inbox')
const statusFilter = ref('PARKED')
const catFilter = ref('ALL')
const searchQuery = ref('')

const draftContent = ref('')
const draftCat = ref('IDEA')

// 想法评估与 1 页孵化卡弹窗
const showEvalModal = ref(false)
const evalTarget = ref(null)
const evalForm = ref({
  desireScore: 3,
  valueScore: 3,
  effortLevel: 'MEDIUM',
  conflictLevel: 'LOW',
  coolingUntil: '',
  decisionOutcome: 'UNDECIDED',
  dropReason: '',
  goalStatement: '',
  mvpAction: '',
  stopLossRule: '',
})

// 知识卡片弹窗
const showNoteModal = ref(false)
const noteForm = ref({ id: null, title: '', tag: '知识沉淀', content: '' })

// 学习主题弹窗
const showLearningModal = ref(false)
const learningForm = ref({
  id: null,
  title: '',
  category: '技术',
  status: 'LEARNING',
  progressPercent: 0,
  resourceLink: '',
  nextAction: '',
  notes: '',
})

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
  { value: 'PARKED', label: '待评估 / 暂存' },
  { value: 'INCUBATING', label: '孵化中' },
  { value: 'SOMEDAY', label: '以后再说' },
  { value: 'PROMOTED', label: '已落地' },
  { value: 'DROPPED', label: '已放下' },
  { value: 'ALL', label: '全部' },
]

const effortOptions = [
  { value: 'LOW', label: '低（2小时内）' },
  { value: 'MEDIUM', label: '中（1~2周）' },
  { value: 'HIGH', label: '高（1个月+）' },
]

const conflictOptions = [
  { value: 'NONE', label: '无冲突（可随时做）' },
  { value: 'LOW', label: '低冲突（可当支线）' },
  { value: 'HIGH', label: '高冲突（会打断当前主线）' },
]

const outcomeOptions = [
  { value: 'UNDECIDED', label: '暂未决定（继续观察）' },
  { value: 'INCUBATING', label: '决定要做（进入孵化卡）' },
  { value: 'SOMEDAY', label: '以后再说（冷静候选池）' },
  { value: 'MERGED', label: '合并进现有项目' },
  { value: 'DROPPED', label: '优雅放下（记录放弃理由）' },
]

const learningCatOptions = [
  { value: '技术', label: '技术' },
  { value: '阅读', label: '阅读' },
  { value: '语言', label: '语言' },
  { value: '理财', label: '理财' },
  { value: '思维', label: '思维' },
  { value: '其他', label: '其他' },
]

const learningStatusOptions = [
  { value: 'PLANNED', label: '计划学习' },
  { value: 'LEARNING', label: '进行中' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'PAUSED', label: '暂停中' },
]

const outcomeLabelMap = {
  UNDECIDED: '待决策',
  INCUBATING: '孵化立项',
  SOMEDAY: '以后再说',
  MERGED: '已合并',
  DROPPED: '已放下',
}

const learningStatusMap = {
  PLANNED: { label: '计划中', type: 'default' },
  LEARNING: { label: '学习中', type: 'info' },
  COMPLETED: { label: '已完成', type: 'success' },
  PAUSED: { label: '暂停', type: 'warning' },
}

const parkedCount = computed(() => props.thoughts.filter((t) => t.status === 'PARKED').length)

const filteredThoughts = computed(() => {
  const q = searchQuery.value.trim().toLowerCase()
  return props.thoughts.filter((th) => {
    if (statusFilter.value === 'PARKED' && th.status !== 'PARKED') return false
    if (statusFilter.value === 'INCUBATING' && th.decisionOutcome !== 'INCUBATING') return false
    if (statusFilter.value === 'SOMEDAY' && th.decisionOutcome !== 'SOMEDAY') return false
    if (statusFilter.value === 'PROMOTED' && th.status !== 'PROMOTED') return false
    if (statusFilter.value === 'DROPPED' && th.status !== 'DROPPED') return false
    if (catFilter.value !== 'ALL' && th.category !== catFilter.value) return false
    if (q && !th.content.toLowerCase().includes(q) && !(th.goalStatement || '').toLowerCase().includes(q)) {
      return false
    }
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

function isCoolingActive(dateStr) {
  if (!dateStr) return false
  const today = new Date().toISOString().slice(0, 10)
  return dateStr >= today
}

function submitThought() {
  const content = draftContent.value.trim()
  if (!content) return
  emit('create-thought', { content, category: draftCat.value })
  draftContent.value = ''
}

function openEvalModal(th) {
  evalTarget.value = th
  evalForm.value = {
    desireScore: th.desireScore ?? 3,
    valueScore: th.valueScore ?? 3,
    effortLevel: th.effortLevel || 'MEDIUM',
    conflictLevel: th.conflictLevel || 'LOW',
    coolingUntil: th.coolingUntil || '',
    decisionOutcome: th.decisionOutcome || 'UNDECIDED',
    dropReason: th.dropReason || '',
    goalStatement: th.goalStatement || '',
    mvpAction: th.mvpAction || '',
    stopLossRule: th.stopLossRule || '',
  }
  showEvalModal.value = true
}

function setCooling7Days() {
  const d = new Date()
  d.setDate(d.getDate() + 7)
  evalForm.value.coolingUntil = d.toISOString().slice(0, 10)
  if (evalForm.value.decisionOutcome === 'UNDECIDED') {
    evalForm.value.decisionOutcome = 'SOMEDAY'
  }
}

function saveEvaluation() {
  if (!evalTarget.value) return
  emit('evaluate-thought', {
    id: evalTarget.value.id,
    ...evalForm.value,
    coolingUntil: evalForm.value.coolingUntil || null,
  })
  showEvalModal.value = false
}

function triggerIncubateMilestone() {
  if (!evalTarget.value) return
  emit('evaluate-thought', {
    id: evalTarget.value.id,
    ...evalForm.value,
    decisionOutcome: 'INCUBATING',
    coolingUntil: evalForm.value.coolingUntil || null,
  })
  emit('incubate-milestone', evalTarget.value.id)
  showEvalModal.value = false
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
  if (noteForm.value.id) emit('update-note', { id: noteForm.value.id, ...payload })
  else emit('create-note', payload)
  showNoteModal.value = false
}

function removeNote() {
  if (!noteForm.value.id) return
  emit('delete-note', noteForm.value.id)
  showNoteModal.value = false
}

function openLearningModal(topic = null) {
  learningForm.value = topic
    ? {
        id: topic.id,
        title: topic.title,
        category: topic.category || '技术',
        status: topic.status || 'LEARNING',
        progressPercent: topic.progressPercent ?? 0,
        resourceLink: topic.resourceLink || '',
        nextAction: topic.nextAction || '',
        notes: topic.notes || '',
      }
    : {
        id: null,
        title: '',
        category: '技术',
        status: 'LEARNING',
        progressPercent: 0,
        resourceLink: '',
        nextAction: '',
        notes: '',
      }
  showLearningModal.value = true
}

function saveLearning() {
  if (!learningForm.value.title.trim()) return
  const payload = {
    title: learningForm.value.title.trim(),
    category: learningForm.value.category,
    status: learningForm.value.status,
    progressPercent: learningForm.value.progressPercent,
    resourceLink: learningForm.value.resourceLink.trim(),
    nextAction: learningForm.value.nextAction.trim(),
    notes: learningForm.value.notes.trim(),
  }
  if (learningForm.value.id) emit('update-learning', { id: learningForm.value.id, ...payload })
  else emit('create-learning', payload)
  showLearningModal.value = false
}

function removeLearning() {
  if (!learningForm.value.id) return
  emit('delete-learning', learningForm.value.id)
  showLearningModal.value = false
}
</script>

<template>
  <div class="section-stack">
    <div class="flex-between">
      <NTabs v-model:value="subTab" type="segment" size="small" style="width: 440px; max-width: 100%">
        <NTab name="inbox">想法孵化漏斗 ({{ parkedCount }})</NTab>
        <NTab name="notes">知识沉淀卡 ({{ notes.length }})</NTab>
        <NTab name="learning">学习主题 ({{ learningTopics.length }})</NTab>
      </NTabs>
      <NButton v-if="subTab === 'notes'" type="primary" size="small" @click="openNoteModal(null)">
        + 新建知识卡
      </NButton>
      <NButton v-else-if="subTab === 'learning'" type="primary" size="small" @click="openLearningModal(null)">
        + 新建学习主题
      </NButton>
    </div>

    <!-- 分页 1：想法评估与孵化漏斗 -->
    <NCard
      v-if="subTab === 'inbox'"
      :bordered="true"
      content-style="padding: 20px; display: flex; flex-direction: column; gap: 16px;"
    >
      <div style="padding-bottom: 16px; border-bottom: 1px solid var(--line)">
        <NInput
          v-model:value="draftContent"
          type="textarea"
          :rows="2"
          maxlength="1000"
          placeholder="冒出新点子、想学的东西或待决策想法，先 1 秒停进来，再决定要不要做、如何做..."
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
            placeholder="搜索想法或目标..."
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
            opacity: th.status === 'DROPPED' ? 0.78 : 1,
          }"
        >
          <div>
            <div class="flex-between" style="margin-bottom: 8px">
              <div class="flex-row" style="gap: 6px">
                <NTag size="small" :type="catTagType(th.category)" :bordered="false">
                  {{ catLabel(th.category) }}
                </NTag>
                <NTag
                  v-if="th.decisionOutcome && th.decisionOutcome !== 'UNDECIDED'"
                  size="small"
                  :type="th.decisionOutcome === 'INCUBATING' ? 'success' : 'default'"
                  :bordered="false"
                >
                  {{ outcomeLabelMap[th.decisionOutcome] || th.decisionOutcome }}
                </NTag>
                <NTag v-if="isCoolingActive(th.coolingUntil)" size="small" type="warning" :bordered="false">
                  冷静至 {{ th.coolingUntil }}
                </NTag>
              </div>
              <span class="muted" style="font-size: 12px">{{ formatTime(th.createdAt) }}</span>
            </div>

            <p style="margin: 0; font-size: 14px; line-height: 1.58; white-space: pre-wrap">{{ th.content }}</p>

            <!-- 已评估摘要 -->
            <div
              v-if="th.desireScore || th.valueScore || th.mvpAction || th.dropReason"
              style="
                margin-top: 10px;
                padding: 10px 12px;
                border-radius: 8px;
                background: var(--bg-surface);
                border: 1px solid var(--line);
                font-size: 12.5px;
                display: flex;
                flex-direction: column;
                gap: 4px;
              "
            >
              <div v-if="th.desireScore || th.valueScore" class="flex-row muted tnum" style="gap: 12px">
                <span v-if="th.desireScore">渴望 {{ th.desireScore }}/5</span>
                <span v-if="th.valueScore">复利 {{ th.valueScore }}/5</span>
                <span v-if="th.effortLevel">投入 {{ th.effortLevel }}</span>
                <span v-if="th.conflictLevel">冲突 {{ th.conflictLevel }}</span>
              </div>
              <div v-if="th.mvpAction" class="secondary">
                <strong style="color: var(--ink-1)">最小第一步：</strong>{{ th.mvpAction }}
              </div>
              <div v-if="th.dropReason" class="muted">
                <strong>放弃留痕：</strong>{{ th.dropReason }}
              </div>
            </div>
          </div>

          <div
            class="flex-row"
            style="justify-content: flex-end; gap: 6px; padding-top: 10px; border-top: 1px solid var(--line)"
          >
            <NButton size="tiny" type="primary" secondary @click="openEvalModal(th)">评估 / 孵化</NButton>
            <template v-if="th.status === 'PARKED'">
              <NButton size="tiny" @click="emit('promote-thought', th.id)">转今日任务</NButton>
              <NButton size="tiny" @click="emit('convert-thought-note', th.id)">沉淀卡片</NButton>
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
    <div v-else-if="subTab === 'notes'">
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

    <!-- 分页 3：学习主题管理 (V2.1) -->
    <div v-else>
      <NCard v-if="learningTopics.length === 0">
        <NEmpty description="还没有学习主题，点击右上角「新建学习主题」开始追踪你的长期技能成长" />
      </NCard>
      <div v-else class="grid-3">
        <NCard
          v-for="tp in learningTopics"
          :key="tp.id"
          hoverable
          style="cursor: pointer"
          content-style="padding: 18px 20px; display: flex; flex-direction: column; justify-content: space-between; gap: 12px; height: 100%;"
          @click="openLearningModal(tp)"
        >
          <div>
            <div class="flex-between" style="margin-bottom: 10px">
              <NTag size="small" :bordered="false">{{ tp.category }}</NTag>
              <NTag
                size="small"
                :type="learningStatusMap[tp.status]?.type || 'default'"
                :bordered="false"
              >
                {{ learningStatusMap[tp.status]?.label || tp.status }}
              </NTag>
            </div>
            <h3 style="margin: 0 0 10px; font-size: 15px; font-weight: 600">{{ tp.title }}</h3>
            <div class="flex-row" style="gap: 10px; margin-bottom: 10px">
              <NProgress type="line" :percentage="tp.progressPercent" :show-indicator="false" :height="6" style="flex: 1" />
              <span class="muted tnum" style="font-size: 12px">{{ tp.progressPercent }}%</span>
            </div>
            <div v-if="tp.nextAction" class="secondary" style="font-size: 12.5px">
              下一步：{{ tp.nextAction }}
            </div>
          </div>
          <div style="font-size: 12.5px; padding-top: 10px; border-top: 1px solid var(--line); color: var(--brand-ink)">
            更新进度与笔记 →
          </div>
        </NCard>
      </div>
    </div>

    <!-- 想法评估 & 1 页孵化卡弹窗 (V2.1) -->
    <NModal v-model:show="showEvalModal" preset="card" title="想法评估与 1 页孵化卡" style="width: min(620px, 95vw)">
      <div v-if="evalTarget" style="display: flex; flex-direction: column; gap: 14px">
        <div class="panel-soft" style="padding: 12px 14px; font-size: 13.5px">
          {{ evalTarget.content }}
        </div>

        <div class="grid-2">
          <div>
            <label class="field-label">内心渴望度（{{ evalForm.desireScore }} / 5）</label>
            <NSlider v-model:value="evalForm.desireScore" :min="1" :max="5" :step="1" />
          </div>
          <div>
            <label class="field-label">长期复利价值（{{ evalForm.valueScore }} / 5）</label>
            <NSlider v-model:value="evalForm.valueScore" :min="1" :max="5" :step="1" />
          </div>
        </div>

        <div class="grid-2">
          <div>
            <label class="field-label">启动投入成本</label>
            <NSelect v-model:value="evalForm.effortLevel" :options="effortOptions" />
          </div>
          <div>
            <label class="field-label">与当前主线冲突度</label>
            <NSelect v-model:value="evalForm.conflictLevel" :options="conflictOptions" />
          </div>
        </div>

        <div class="grid-2">
          <div>
            <label class="field-label">决策去向（要不要做）</label>
            <NSelect v-model:value="evalForm.decisionOutcome" :options="outcomeOptions" />
          </div>
          <div>
            <label class="field-label">冷静期截止日（可选）</label>
            <div class="flex-row" style="flex-wrap: nowrap">
              <input v-model="evalForm.coolingUntil" type="date" class="field" />
              <NButton size="small" @click="setCooling7Days">+7天冷静</NButton>
            </div>
          </div>
        </div>

        <div v-if="evalForm.decisionOutcome === 'DROPPED'">
          <label class="field-label">优雅放弃理由（留痕防反复内耗）</label>
          <NInput
            v-model:value="evalForm.dropReason"
            type="textarea"
            :rows="2"
            maxlength="500"
            placeholder="例如：当前求职主线优先级更高，该方向回报周期太长，主动放弃。"
          />
        </div>

        <div
          v-else
          class="panel-soft"
          style="padding: 14px; display: flex; flex-direction: column; gap: 10px"
        >
          <div style="font-size: 13px; font-weight: 600">1 页孵化卡（解决：如何做）</div>
          <div>
            <label class="field-label">目标定义（做成什么样算成功）</label>
            <NInput v-model:value="evalForm.goalStatement" maxlength="300" placeholder="一句话说清要产出的结果..." />
          </div>
          <div>
            <label class="field-label">2 小时最小验证动作（MVP 第一步）</label>
            <NInput v-model:value="evalForm.mvpAction" maxlength="300" placeholder="这周末花 2 小时就能落地验证的最小动作..." />
          </div>
          <div>
            <label class="field-label">止损线（什么信号说明该停掉）</label>
            <NInput v-model:value="evalForm.stopLossRule" maxlength="300" placeholder="例如：连续 2 周没推进或验证无正反馈即归档" />
          </div>
        </div>

        <div class="flex-between" style="margin-top: 4px">
          <NButton
            v-if="evalForm.decisionOutcome !== 'DROPPED'"
            size="small"
            type="success"
            secondary
            @click="triggerIncubateMilestone"
          >
            一键立项为阶段里程碑
          </NButton>
          <span v-else></span>
          <div class="flex-row">
            <NButton @click="showEvalModal = false">取消</NButton>
            <NButton type="primary" @click="saveEvaluation">保存评估</NButton>
          </div>
        </div>
      </div>
    </NModal>

    <!-- 知识卡片编辑弹窗 -->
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

    <!-- 学习主题弹窗 (V2.1) -->
    <NModal
      v-model:show="showLearningModal"
      preset="card"
      :title="learningForm.id ? '更新学习主题' : '新建学习主题'"
      style="width: min(560px, 94vw)"
    >
      <div style="display: flex; flex-direction: column; gap: 14px">
        <div>
          <label class="field-label">学习主题 / 课程 / 技能名称</label>
          <NInput v-model:value="learningForm.title" maxlength="120" placeholder="例如：高并发系统设计与分布式一致性" />
        </div>
        <div class="grid-2">
          <div>
            <label class="field-label">分类</label>
            <NSelect v-model:value="learningForm.category" :options="learningCatOptions" />
          </div>
          <div>
            <label class="field-label">当前状态</label>
            <NSelect v-model:value="learningForm.status" :options="learningStatusOptions" />
          </div>
        </div>
        <div>
          <label class="field-label">当前进度（{{ learningForm.progressPercent }}%）</label>
          <NSlider v-model:value="learningForm.progressPercent" :min="0" :max="100" :step="5" />
        </div>
        <div>
          <label class="field-label">下一步学习动作</label>
          <NInput v-model:value="learningForm.nextAction" maxlength="220" placeholder="例如：读完第 5 章并输出 1 张知识卡" />
        </div>
        <div>
          <label class="field-label">参考资料链接（可选）</label>
          <NInput v-model:value="learningForm.resourceLink" maxlength="300" placeholder="https://..." />
        </div>
        <div>
          <label class="field-label">学习笔记与收获</label>
          <NInput v-model:value="learningForm.notes" type="textarea" :rows="3" maxlength="1500" />
        </div>
        <div class="flex-between" style="margin-top: 4px">
          <NButton v-if="learningForm.id" quaternary type="error" size="small" @click="removeLearning">删除主题</NButton>
          <span v-else></span>
          <div class="flex-row">
            <NButton @click="showLearningModal = false">取消</NButton>
            <NButton type="primary" :disabled="!learningForm.title.trim()" @click="saveLearning">保存</NButton>
          </div>
        </div>
      </div>
    </NModal>
  </div>
</template>
