<script setup>
import { computed, nextTick, ref } from 'vue'
import {
  NButton,
  NCard,
  NCheckbox,
  NEmpty,
  NInput,
  NModal,
  NTag,
  useMessage,
} from 'naive-ui'
import { api } from '../api/client'

const props = defineProps({
  goal: { type: Object, required: true },
  tasks: { type: Array, required: true },
  habitMatrix: { type: Object, required: true },
  todayReview: { type: Object, default: null },
  personalReminders: { type: Array, default: () => [] },
  medications: { type: Array, default: () => [] },
  butlerBriefing: { type: Object, default: null },
  butlerPatrolling: { type: Boolean, default: false },
})

const emit = defineEmits([
  'navigate',
  'butler-patrol',
  'dismiss-butler-alert',
  'open-evening-draft',
  'save-evening-review',
  'open-notify-settings',
  'toggle-task',
  'create-task',
  'toggle-habit',
  'toggle-dose',
  'complete-reminder',
  'snooze-reminder',
  'quick-energy',
  'executed',
])

const message = useMessage()
const inputText = ref('')
const sending = ref(false)
const executingMap = ref({})
const executedMap = ref({})
const scrollRef = ref(null)
const quickTaskTitle = ref('')

// 晚间收口弹窗
const showEveningModal = ref(false)
const eveningLoading = ref(false)
const eveningForm = ref({
  energyLevel: 4,
  progressNote: '',
  distractionNote: '',
})

const energyOptions = [
  { level: 1, label: '1 · 疲惫' },
  { level: 2, label: '2 · 偏乱' },
  { level: 3, label: '3 · 平稳' },
  { level: 4, label: '4 · 专注' },
  { level: 5, label: '5 · 极佳' },
]

const messages = ref([
  {
    id: 'welcome',
    role: 'assistant',
    mode: 'LOCAL',
    text: '我是你的 AnchorOS 私人管家。今天的大小事我已经帮你盯好了，右边是当前最需要你点一下处理的卡片。\n\n你可以直接用一句话使唤我（记账、建提醒、查指标、查药量、加书单），我会先整理成草稿卡，你点「确认执行」再入库。',
    actions: [],
  },
])

const quickPrompts = [
  '午饭花了32块，微信付的',
  '明天上午9点提醒我带医保卡复查',
  '本月支出和账户余额是多少？',
  '我最近看病、吃药和证件到期情况怎么样？',
]

const alerts = computed(() => props.butlerBriefing?.alerts || [])
const careTips = computed(() => props.butlerBriefing?.careTips || [])

const pendingMeds = computed(() =>
  props.medications.filter(
    (m) => m.active && (m.slots || ['全天']).some((s) => !(m.todayTakenSlots || []).includes(s))
  )
)

const pendingReminders = computed(() =>
  props.personalReminders.filter((r) => r.status !== 'DONE').slice(0, 4)
)

const todoTasks = computed(() => props.tasks.filter((t) => t.status !== 'DONE'))
const doneTasks = computed(() => props.tasks.filter((t) => t.status === 'DONE'))

const todayHabits = computed(() => props.habitMatrix?.habits || [])
const currentEnergy = computed(() => props.todayReview?.energyLevel || 3)

function levelTag(lv) {
  return { URGENT: 'error', WARNING: 'warning', INFO: 'info' }[lv] || 'default'
}

function levelLabel(lv) {
  return { URGENT: '急需关注', WARNING: '提醒', INFO: '建议' }[lv] || lv
}

function scrollToBottom() {
  nextTick(() => {
    if (scrollRef.value) {
      scrollRef.value.scrollTop = scrollRef.value.scrollHeight
    }
  })
}

async function sendMessage(preset = null) {
  const text = (preset ?? inputText.value).trim()
  if (!text || sending.value) return
  if (!preset) inputText.value = ''

  messages.value.push({
    id: `u-${Date.now()}`,
    role: 'user',
    text,
    actions: [],
  })
  scrollToBottom()

  sending.value = true
  try {
    const res = await api.chatWithButler(text)
    messages.value.push({
      id: `a-${Date.now()}`,
      role: 'assistant',
      mode: res.mode || 'LOCAL',
      text: res.reply || '已处理完成。',
      actions: res.actions || [],
    })
    scrollToBottom()
  } catch (err) {
    messages.value.push({
      id: `e-${Date.now()}`,
      role: 'assistant',
      mode: 'ERROR',
      text: `管家暂时开小差了：${err.message}`,
      actions: [],
    })
    scrollToBottom()
  } finally {
    sending.value = false
  }
}

async function executeDraft(action) {
  if (!action || executingMap.value[action.id] || executedMap.value[action.id]) return
  executingMap.value = { ...executingMap.value, [action.id]: true }
  try {
    const res = await api.executeButlerAction(action.type, action.payload || {})
    executedMap.value = { ...executedMap.value, [action.id]: res.summary || '已执行' }
    message.success(res.summary || '已确认写入')
    emit('executed', res)
  } catch (err) {
    message.error(err.message)
  } finally {
    executingMap.value = { ...executingMap.value, [action.id]: false }
  }
}

function triggerEveningDraft() {
  eveningLoading.value = true
  emit('open-evening-draft', (draft) => {
    eveningLoading.value = false
    if (draft) {
      eveningForm.value = {
        energyLevel: draft.suggestedEnergy ?? 4,
        progressNote: draft.draftProgressNote || '',
        distractionNote: draft.draftDistractionNote || '',
      }
      showEveningModal.value = true
    }
  })
}

function submitEveningReview() {
  emit('save-evening-review', {
    energyLevel: eveningForm.value.energyLevel,
    progressNote: eveningForm.value.progressNote,
    distractionNote: eveningForm.value.distractionNote,
  })
  showEveningModal.value = false
}

function addQuickTask() {
  const t = quickTaskTitle.value.trim()
  if (!t) return
  emit('create-task', t)
  quickTaskTitle.value = ''
}
</script>

<template>
  <div class="bh-layout">
    <!-- 左侧主栏：管家对话流 -->
    <div class="bh-chat-col">
      <NCard :bordered="true" content-style="padding: 14px 16px; display: flex; flex-direction: column; height: 100%;">
        <!-- 管家问候头 -->
        <div class="bh-header">
          <div>
            <div style="display: flex; align-items: center; gap: 8px; flex-wrap: wrap">
              <NTag size="small" type="primary" :bordered="false">✨ 私人管家</NTag>
              <strong style="font-size: 15.5px">
                {{ butlerBriefing?.greeting || '你好，随时把事情交给我' }}
              </strong>
            </div>
            <div class="muted tnum" style="font-size: 12px; margin-top: 4px">
              待办 {{ todoTasks.length }} 项 · 待服药 {{ butlerBriefing?.pendingMedDosesToday ?? 0 }} 次 · 7日内提醒 {{ butlerBriefing?.dueRemindersCount ?? 0 }} 条
            </div>
          </div>
          <div style="display: flex; gap: 6px; flex-wrap: wrap">
            <NButton size="tiny" type="primary" secondary :loading="eveningLoading" @click="triggerEveningDraft">
              晚间收口
            </NButton>
            <NButton size="tiny" :loading="butlerPatrolling" @click="emit('patrol')">巡检</NButton>
            <NButton size="tiny" quaternary @click="emit('open-notify-settings')">推送</NButton>
          </div>
        </div>

        <!-- 管家今日贴士 -->
        <div v-if="careTips.length" class="bh-tips">
          <div v-for="(tip, idx) in careTips" :key="idx">{{ tip }}</div>
        </div>

        <!-- 对话消息流 -->
        <div ref="scrollRef" class="bh-messages">
          <div
            v-for="m in messages"
            :key="m.id"
            class="bh-msg-row"
            :class="m.role === 'user' ? 'is-user' : 'is-butler'"
          >
            <div class="bh-bubble" :class="m.role === 'user' ? 'bubble-user' : 'bubble-butler'">
              <div class="bh-msg-text">{{ m.text }}</div>

              <!-- 草稿确认卡片 -->
              <div v-if="m.actions && m.actions.length" class="bh-drafts">
                <div v-for="act in m.actions" :key="act.id" class="bh-draft-card">
                  <div class="bh-draft-head">
                    <NTag size="tiny" type="info" :bordered="false">{{ act.label }}</NTag>
                    <NButton
                      v-if="!executedMap[act.id]"
                      size="tiny"
                      type="primary"
                      :loading="Boolean(executingMap[act.id])"
                      @click="executeDraft(act)"
                    >
                      确认执行 ✓
                    </NButton>
                    <NTag v-else size="tiny" type="success" :bordered="false">✓ 已写入</NTag>
                  </div>
                  <div class="bh-draft-summary">{{ act.summary }}</div>
                </div>
              </div>
            </div>
          </div>
        </div>

        <!-- 快捷托付示例 -->
        <div class="bh-prompts">
          <button
            v-for="p in quickPrompts"
            :key="p"
            type="button"
            class="bh-prompt-chip"
            @click="sendMessage(p)"
          >
            {{ p }}
          </button>
        </div>

        <!-- 底部输入框 -->
        <div class="bh-input-bar">
          <NInput
            v-model:value="inputText"
            placeholder="一句话吩咐管家：记账、设提醒、查指标、查药量..."
            :disabled="sending"
            @keyup.enter="sendMessage()"
          />
          <NButton type="primary" :loading="sending" :disabled="!inputText.trim()" @click="sendMessage()">
            发送
          </NButton>
        </div>
      </NCard>
    </div>

    <!-- 右侧栏：主动卡片流 -->
    <div class="bh-cards-col">
      <!-- 1. 主动巡检预警卡片 -->
      <NCard
        v-if="alerts.length"
        size="small"
        :bordered="true"
        title="🔔 管家主动提醒"
      >
        <div class="card-stack">
          <div v-for="al in alerts" :key="al.id" class="proactive-item">
            <div class="proactive-top">
              <div style="display: flex; align-items: center; gap: 6px; flex-wrap: wrap">
                <NTag size="tiny" :type="levelTag(al.level)" :bordered="false">{{ levelLabel(al.level) }}</NTag>
                <strong style="font-size: 13px">{{ al.title }}</strong>
              </div>
              <div style="display: flex; gap: 4px; flex-shrink: 0">
                <NButton v-if="al.targetView" size="tiny" text type="primary" @click="emit('navigate', al.targetView)">
                  去处理
                </NButton>
                <NButton size="tiny" text @click="emit('dismiss-butler-alert', al.id)">知道了</NButton>
              </div>
            </div>
            <div v-if="al.message" class="muted" style="font-size: 12px; margin-top: 4px">{{ al.message }}</div>
          </div>
        </div>
      </NCard>

      <!-- 2. 今日待服药卡 -->
      <NCard v-if="pendingMeds.length" size="small" :bordered="true" title="💊 待服药打卡">
        <div class="card-stack">
          <div v-for="m in pendingMeds" :key="m.id" class="proactive-item">
            <div style="display: flex; justify-content: space-between; align-items: center; gap: 8px; flex-wrap: wrap">
              <div>
                <strong style="font-size: 13px">{{ m.drugName }}</strong>
                <span class="muted" style="font-size: 12px; margin-left: 6px">{{ m.dosage }} · {{ m.timingNote }}</span>
              </div>
              <div style="display: flex; gap: 6px; flex-wrap: wrap">
                <NButton
                  v-for="slot in m.slots || ['全天']"
                  :key="slot"
                  size="tiny"
                  :type="(m.todayTakenSlots || []).includes(slot) ? 'primary' : 'default'"
                  :secondary="!(m.todayTakenSlots || []).includes(slot)"
                  @click="emit('toggle-dose', { planId: m.id, slot })"
                >
                  {{ (m.todayTakenSlots || []).includes(slot) ? `✓ ${slot}` : `${slot} 打卡` }}
                </NButton>
              </div>
            </div>
          </div>
        </div>
      </NCard>

      <!-- 3. 今日到期备忘 -->
      <NCard v-if="pendingReminders.length" size="small" :bordered="true" title="📌 待办提醒">
        <div class="card-stack">
          <div v-for="r in pendingReminders" :key="r.id" class="proactive-item">
            <div class="proactive-top">
              <div>
                <strong style="font-size: 13px">{{ r.title }}</strong>
                <div class="muted tnum" style="font-size: 11.5px">
                  {{ r.remindDate || '未设日期' }} {{ r.remindTime || '' }}
                </div>
              </div>
              <div style="display: flex; gap: 4px">
                <NButton size="tiny" type="primary" secondary @click="emit('complete-reminder', r.id)">完成 ✓</NButton>
                <NButton size="tiny" quaternary @click="emit('snooze-reminder', r.id)">+1天</NButton>
              </div>
            </div>
          </div>
        </div>
      </NCard>

      <!-- 4. 主线与今日聚焦 -->
      <NCard size="small" :bordered="true" title="🎯 唯一主线与今日聚焦">
        <div style="font-size: 13px; font-weight: 600; margin-bottom: 8px">
          {{ goal.title || '暂未设定主线' }}
        </div>
        <div class="card-stack">
          <div v-for="t in [...todoTasks, ...doneTasks]" :key="t.id" class="task-line">
            <NCheckbox :checked="t.status === 'DONE'" @update:checked="emit('toggle-task', t.id)">
              <span :style="{ textDecoration: t.status === 'DONE' ? 'line-through' : 'none', opacity: t.status === 'DONE' ? 0.55 : 1 }">
                {{ t.title }}
              </span>
            </NCheckbox>
          </div>
          <NEmpty v-if="!tasks.length" description="今天还没有聚焦任务" size="small" />
        </div>
        <div style="display: flex; gap: 6px; margin-top: 10px">
          <NInput v-model:value="quickTaskTitle" size="small" placeholder="快速加一件今日聚焦..." @keyup.enter="addQuickTask" />
          <NButton size="small" @click="addQuickTask">添加</NButton>
        </div>
      </NCard>

      <!-- 5. 今日状态与习惯 -->
      <NCard size="small" :bordered="true" title="🌿 今日精力与习惯">
        <div style="display: flex; gap: 6px; align-items: center; margin-bottom: 10px; flex-wrap: wrap">
          <span class="muted" style="font-size: 12px">精力：</span>
          <NButton
            v-for="lv in 5"
            :key="lv"
            size="tiny"
            :type="currentEnergy === lv ? 'primary' : 'default'"
            :secondary="currentEnergy !== lv"
            @click="emit('quick-energy', lv)"
          >
            {{ lv }}
          </NButton>
        </div>
        <div v-if="todayHabits.length" style="display: flex; gap: 6px; flex-wrap: wrap">
          <NButton
            v-for="h in todayHabits"
            :key="h.id"
            size="tiny"
            :type="h.days?.[h.days.length - 1] ? 'primary' : 'default'"
            :secondary="!h.days?.[h.days.length - 1]"
            @click="emit('toggle-habit', h.id)"
          >
            {{ h.days?.[h.days.length - 1] ? `✓ ${h.name}` : h.name }}
          </NButton>
        </div>
      </NCard>
    </div>

    <!-- 晚间一键收口弹窗 -->
    <NModal v-model:show="showEveningModal" preset="card" title="晚间一键收口 · 今日复盘初稿" style="width: min(520px, 94vw)">
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div style="display: flex; gap: 6px; flex-wrap: wrap">
          <NButton
            v-for="opt in energyOptions"
            :key="opt.level"
            size="small"
            :type="eveningForm.energyLevel === opt.level ? 'primary' : 'default'"
            @click="eveningForm.energyLevel = opt.level"
          >
            {{ opt.label }}
          </NButton>
        </div>
        <NInput v-model:value="eveningForm.progressNote" type="textarea" :rows="3" placeholder="今日推进与收获..." />
        <NInput v-model:value="eveningForm.distractionNote" type="textarea" :rows="2" placeholder="耗能点与明日微调..." />
        <div style="display: flex; justify-content: flex-end; gap: 8px">
          <NButton @click="showEveningModal = false">取消</NButton>
          <NButton type="primary" @click="submitEveningReview">确认落库 ✓</NButton>
        </div>
      </div>
    </NModal>
  </div>
</template>

<style scoped>
.bh-layout {
  display: grid;
  grid-template-columns: minmax(340px, 1.35fr) minmax(300px, 1fr);
  gap: 14px;
  align-items: start;
}
@media (max-width: 960px) {
  .bh-layout {
    grid-template-columns: 1fr;
  }
}
.bh-chat-col {
  height: calc(100vh - 150px);
  min-height: 520px;
}
.bh-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 10px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--border-color);
}
.bh-tips {
  margin-top: 10px;
  padding: 8px 12px;
  border-radius: 8px;
  border-left: 3px solid var(--brand, #2080f0);
  background: var(--bg-soft, rgba(128, 128, 128, 0.06));
  font-size: 12.5px;
  line-height: 1.5;
}
.bh-messages {
  flex: 1;
  overflow-y: auto;
  padding: 12px 4px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.bh-msg-row {
  display: flex;
}
.bh-msg-row.is-user {
  justify-content: flex-end;
}
.bh-bubble {
  max-width: 88%;
  padding: 10px 13px;
  border-radius: 12px;
  font-size: 13.5px;
  line-height: 1.55;
  white-space: pre-wrap;
}
.bubble-user {
  background: var(--brand, #2080f0);
  color: #fff;
  border-bottom-right-radius: 4px;
}
.bubble-butler {
  background: var(--bg-soft, rgba(128, 128, 128, 0.08));
  border: 1px solid var(--border-color);
  border-bottom-left-radius: 4px;
}
.bh-drafts {
  margin-top: 8px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.bh-draft-card {
  padding: 8px 10px;
  border-radius: 8px;
  background: var(--bg-card);
  border: 1px solid var(--border-color);
}
.bh-draft-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}
.bh-draft-summary {
  margin-top: 4px;
  font-size: 12.5px;
}
.bh-prompts {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
  padding: 8px 0;
  border-top: 1px solid var(--border-color);
}
.bh-prompt-chip {
  font-size: 12px;
  padding: 4px 10px;
  border-radius: 14px;
  border: 1px solid var(--border-color);
  background: transparent;
  color: inherit;
  cursor: pointer;
}
.bh-prompt-chip:hover {
  border-color: var(--brand, #2080f0);
}
.bh-input-bar {
  display: flex;
  gap: 8px;
  padding-top: 6px;
}
.bh-cards-col {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.card-stack {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.proactive-item {
  padding: 8px 10px;
  border-radius: 8px;
  border: 1px solid var(--border-color);
}
.proactive-top {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 8px;
}
.task-line {
  font-size: 13px;
}
.muted {
  color: var(--text-secondary);
}
</style>
