<script setup>
import { computed, ref } from 'vue'
import {
  NButton,
  NDrawer,
  NDrawerContent,
  NEmpty,
  NImage,
  NImageGroup,
  NInput,
  NModal,
  NSelect,
  NSwitch,
  NTab,
  NTabs,
  NTag,
  useMessage,
} from 'naive-ui'
import { api } from '../api/client'

const props = defineProps({
  show: { type: Boolean, default: false },
  personalReminders: { type: Array, default: () => [] },
  crossReminders: { type: Array, default: () => [] },
  medications: { type: Array, default: () => [] },
})

const emit = defineEmits([
  'update:show',
  'create-reminder',
  'update-reminder',
  'complete-reminder',
  'snooze-reminder',
  'toggle-pin-reminder',
  'delete-reminder',
  'toggle-dose',
  'navigate',
  'open-notify-settings',
])

const message = useMessage()
const activeTab = ref('upcoming')

const categoryOptions = [
  { value: 'GENERAL', label: '通用备忘' },
  { value: 'MEDICAL', label: '看病 / 复查' },
  { value: 'LIFE', label: '生活事务' },
  { value: 'FINANCE', label: '账单 / 理财' },
  { value: 'WORK', label: '工作跟进' },
  { value: 'BIRTHDAY', label: '生日 / 纪念日' },
]

const repeatOptions = [
  { value: 'NONE', label: '不重复（单次）' },
  { value: 'DAILY', label: '每天重复' },
  { value: 'WEEKLY', label: '每周重复' },
  { value: 'MONTHLY', label: '每月重复' },
  { value: 'YEARLY', label: '每年重复' },
]

const priorityOptions = [
  { value: 'NORMAL', label: '普通' },
  { value: 'HIGH', label: '重要 / 紧急' },
]

function catLabel(c) {
  return categoryOptions.find((x) => x.value === c)?.label || c
}

function catTagType(c) {
  return { MEDICAL: 'error', FINANCE: 'info', LIFE: 'success', WORK: 'warning', BIRTHDAY: 'warning' }[c] || 'default'
}

function repeatLabel(r) {
  return { DAILY: '每天', WEEKLY: '每周', MONTHLY: '每月', YEARLY: '每年' }[r] || ''
}

function parseAttachments(raw) {
  if (!raw) return []
  return raw
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean)
}

function isImageUrl(url) {
  return /\.(png|jpe?g|webp|gif)$/i.test(url)
}

function daysDiffFromToday(isoDate) {
  if (!isoDate) return null
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  const [y, m, d] = String(isoDate).split('-').map(Number)
  if (!y || !m || !d) return null
  const target = new Date(y, m - 1, d)
  return Math.round((target - today) / (1000 * 60 * 60 * 24))
}

function formatDateCountdown(isoDate, time) {
  if (!isoDate) return '常驻备忘'
  const diff = daysDiffFromToday(isoDate)
  const suffix = time ? ` ${time}` : ''
  if (diff < 0) return `已逾期 ${Math.abs(diff)} 天 (${isoDate}${suffix})`
  if (diff === 0) return `今天${suffix}`
  if (diff === 1) return `明天${suffix}`
  return `${diff} 天后 (${isoDate}${suffix})`
}

const activeMedications = computed(() => props.medications.filter((m) => m.active))
const pendingReminders = computed(() => props.personalReminders.filter((r) => r.status !== 'DONE'))
const doneReminders = computed(() => props.personalReminders.filter((r) => r.status === 'DONE'))
const nonPersonalCrossReminders = computed(() =>
  props.crossReminders.filter((r) => r.type !== 'PERSONAL')
)

// ==================== Add / Edit Reminder Modal ====================
const showModal = ref(false)
const editingId = ref(null)
const uploading = ref(false)
const form = ref({
  title: '',
  content: '',
  category: 'GENERAL',
  remindDate: '',
  remindTime: '',
  repeatRule: 'NONE',
  priority: 'NORMAL',
  pinned: false,
  attachments: [],
})

function openCreate(presetCategory = 'GENERAL') {
  editingId.value = null
  form.value = {
    title: '',
    content: '',
    category: presetCategory,
    remindDate: new Date().toISOString().slice(0, 10),
    remindTime: '09:00',
    repeatRule: 'NONE',
    priority: 'NORMAL',
    pinned: false,
    attachments: [],
  }
  showModal.value = true
}

function openEdit(r) {
  editingId.value = r.id
  form.value = {
    title: r.title || '',
    content: r.content || '',
    category: r.category || 'GENERAL',
    remindDate: r.remindDate || '',
    remindTime: r.remindTime || '',
    repeatRule: r.repeatRule || 'NONE',
    priority: r.priority || 'NORMAL',
    pinned: Boolean(r.pinned),
    attachments: parseAttachments(r.attachmentUrls),
  }
  showModal.value = true
}

async function handleFileUpload(e) {
  const file = e.target.files?.[0]
  if (!file) return
  uploading.value = true
  try {
    const res = await api.uploadFile(file)
    form.value.attachments.push(res.url)
    message.success(`已上传附件：${res.originalName}`)
  } catch (err) {
    message.error(err.message || '附件上传失败')
  } finally {
    uploading.value = false
    e.target.value = ''
  }
}

function removeAttachment(idx) {
  form.value.attachments.splice(idx, 1)
}

function submitForm() {
  if (!form.value.title.trim()) return
  const payload = {
    title: form.value.title.trim(),
    content: form.value.content.trim(),
    category: form.value.category,
    remindDate: form.value.remindDate || null,
    remindTime: form.value.remindTime || null,
    repeatRule: form.value.repeatRule,
    priority: form.value.priority,
    pinned: Boolean(form.value.pinned),
    attachmentUrls: form.value.attachments.join(','),
  }
  if (editingId.value) {
    emit('update-reminder', { id: editingId.value, ...payload })
  } else {
    emit('create-reminder', payload)
  }
  showModal.value = false
}

// 浏览器桌面通知授权按钮
async function requestBrowserNotify() {
  if (typeof window === 'undefined' || !('Notification' in window)) {
    message.warning('当前浏览器不支持桌面通知')
    return
  }
  const perm = await Notification.requestPermission()
  if (perm === 'granted') {
    message.success('已开启浏览器提醒通知')
    new Notification('AnchorOS 提醒已开启', {
      body: '有到期备忘或服药时间点时，页面打开状态下会温和提醒你。',
    })
  } else {
    message.info('未授予通知权限，站内红点与首页提醒仍正常生效')
  }
}

function jumpDomain(domain) {
  emit('update:show', false)
  emit('navigate', domain)
}

defineExpose({ openCreate })
</script>

<template>
  <NDrawer
    :show="show"
    :width="520"
    style="max-width: 96vw"
    placement="right"
    @update:show="(v) => emit('update:show', v)"
  >
    <NDrawerContent closable>
      <template #header>
        <div class="flex-between" style="width: 100%; padding-right: 12px">
          <div class="flex-row" style="gap: 8px">
            <span style="font-weight: 600; font-size: 16px">提醒与备忘中心</span>
            <NTag size="small" type="info" :bordered="false" class="tnum">
              {{ pendingReminders.length }} 条待办
            </NTag>
          </div>
          <NButton type="primary" size="small" @click="openCreate()">+ 新建提醒 / 备忘</NButton>
        </div>
      </template>

      <div style="display: flex; flex-direction: column; gap: 16px">
        <div class="flex-between" style="gap: 8px; flex-wrap: wrap">
          <NTabs v-model:value="activeTab" type="segment" size="small" style="flex: 1; min-width: 200px">
            <NTab name="upcoming">待办与用药 ({{ pendingReminders.length }})</NTab>
            <NTab name="done">已完成 ({{ doneReminders.length }})</NTab>
          </NTabs>
          <div class="flex-row" style="gap: 6px">
            <NButton size="tiny" secondary type="primary" @click="emit('open-notify-settings')">飞书/邮件推送</NButton>
            <NButton size="tiny" secondary @click="requestBrowserNotify">桌面通知</NButton>
          </div>
        </div>

        <!-- Tab 1: 今日用药 + 待办提醒 + 跨模块自动提醒 -->
        <template v-if="activeTab === 'upcoming'">
          <!-- 今日用药提醒区 -->
          <section v-if="activeMedications.length > 0" class="panel-soft" style="padding: 14px">
            <div class="flex-between" style="margin-bottom: 10px">
              <div class="flex-row" style="gap: 6px">
                <NTag size="small" type="error" :bordered="false">今日用药提醒</NTag>
                <span class="muted" style="font-size: 12px">点击时间点打勾记录已服药</span>
              </div>
              <NButton text type="primary" size="tiny" @click="jumpDomain('health')">管理处方 →</NButton>
            </div>

            <div style="display: flex; flex-direction: column; gap: 10px">
              <div
                v-for="m in activeMedications"
                :key="m.id"
                style="padding: 10px 12px; border-radius: 8px; background: var(--bg-surface); border: 1px solid var(--line)"
              >
                <div class="flex-between" style="gap: 8px; margin-bottom: 4px">
                  <strong style="font-size: 14px">{{ m.drugName }}</strong>
                  <span class="muted tnum" style="font-size: 12px">{{ m.dosage }} · {{ m.frequency }}</span>
                </div>
                <div v-if="m.timingNote" class="secondary" style="font-size: 12.5px; margin-bottom: 8px">
                  吃法：{{ m.timingNote }}
                </div>
                <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
                  <NButton
                    v-for="slot in m.slots || ['全天']"
                    :key="slot"
                    size="tiny"
                    :type="(m.todayTakenSlots || []).includes(slot) ? 'primary' : 'default'"
                    :secondary="!(m.todayTakenSlots || []).includes(slot)"
                    @click="emit('toggle-dose', { planId: m.id, slot })"
                  >
                    {{ (m.todayTakenSlots || []).includes(slot) ? `✓ ${slot} 已吃` : `${slot} 待吃` }}
                  </NButton>
                </div>
              </div>
            </div>
          </section>

          <!-- 我的提醒与备忘列表 -->
          <div>
            <div class="flex-between" style="margin-bottom: 8px">
              <span style="font-size: 13px; font-weight: 600">我的提醒与备忘</span>
              <span class="muted" style="font-size: 12px">周期提醒完成后会自动顺延到下一期</span>
            </div>

            <NEmpty v-if="pendingReminders.length === 0" description="暂无待办提醒，点右上角记一条备忘吧" style="padding: 20px 0" />
            <div v-else style="display: flex; flex-direction: column; gap: 10px">
              <div
                v-for="r in pendingReminders"
                :key="r.id"
                style="padding: 12px 14px; border-radius: 10px; border: 1px solid var(--line); background: var(--bg-surface)"
              >
                <div class="flex-between-start" style="gap: 8px; margin-bottom: 6px">
                  <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
                    <NTag v-if="r.pinned" size="tiny" type="warning" :bordered="false">置顶</NTag>
                    <NTag size="tiny" :type="catTagType(r.category)" :bordered="false">{{ catLabel(r.category) }}</NTag>
                    <NTag v-if="r.priority === 'HIGH'" size="tiny" type="error" :bordered="false">重要</NTag>
                    <NTag v-if="repeatLabel(r.repeatRule)" size="tiny" type="info" :bordered="false">
                      {{ repeatLabel(r.repeatRule) }}
                    </NTag>
                  </div>
                  <span
                    class="tnum"
                    style="font-size: 12px; flex-shrink: 0"
                    :style="{
                      color:
                        daysDiffFromToday(r.remindDate) !== null && daysDiffFromToday(r.remindDate) <= 0
                          ? 'var(--err-ink, #d03050)'
                          : 'var(--ink-3)',
                      fontWeight:
                        daysDiffFromToday(r.remindDate) !== null && daysDiffFromToday(r.remindDate) <= 0 ? 600 : 400,
                    }"
                  >
                    {{ formatDateCountdown(r.remindDate, r.remindTime) }}
                  </span>
                </div>

                <div style="font-size: 14px; font-weight: 600; margin-bottom: 4px">{{ r.title }}</div>
                <p
                  v-if="r.content"
                  class="secondary"
                  style="margin: 0 0 8px; font-size: 12.5px; line-height: 1.55; white-space: pre-wrap"
                >
                  {{ r.content }}
                </p>

                <!-- 备忘附件预览 -->
                <div v-if="parseAttachments(r.attachmentUrls).length" style="display: flex; gap: 8px; flex-wrap: wrap; margin-bottom: 8px">
                  <NImageGroup>
                    <template v-for="(url, idx) in parseAttachments(r.attachmentUrls)" :key="idx">
                      <NImage
                        v-if="isImageUrl(url)"
                        :src="url"
                        width="52"
                        height="52"
                        object-fit="cover"
                        style="border-radius: 6px; border: 1px solid var(--line)"
                      />
                      <a
                        v-else
                        :href="url"
                        target="_blank"
                        rel="noopener noreferrer"
                        class="panel-soft"
                        style="padding: 4px 8px; font-size: 12px; text-decoration: none; color: var(--brand-ink)"
                      >
                        附件 {{ idx + 1 }}
                      </a>
                    </template>
                  </NImageGroup>
                </div>

                <div class="flex-between" style="padding-top: 8px; border-top: 1px solid var(--line)">
                  <div class="flex-row" style="gap: 6px">
                    <NButton size="tiny" type="primary" secondary @click="emit('complete-reminder', r.id)">
                      ✓ 完成
                    </NButton>
                    <NButton v-if="r.remindDate" size="tiny" @click="emit('snooze-reminder', { id: r.id, days: 1 })">
                      +1天
                    </NButton>
                    <NButton size="tiny" quaternary @click="emit('toggle-pin-reminder', r.id)">
                      {{ r.pinned ? '取消置顶' : '置顶' }}
                    </NButton>
                  </div>
                  <div class="flex-row" style="gap: 4px">
                    <NButton size="tiny" quaternary @click="openEdit(r)">编辑</NButton>
                    <NButton size="tiny" quaternary type="error" @click="emit('delete-reminder', r.id)">删除</NButton>
                  </div>
                </div>
              </div>
            </div>
          </div>

          <!-- 跨模块自动聚合提醒 -->
          <div v-if="nonPersonalCrossReminders.length > 0">
            <div style="font-size: 13px; font-weight: 600; margin-bottom: 8px">来自各模块的自动提醒</div>
            <div style="display: flex; flex-direction: column; gap: 6px">
              <button
                v-for="(c, idx) in nonPersonalCrossReminders"
                :key="`${c.type}-${idx}`"
                type="button"
                class="panel-soft flex-between"
                style="padding: 9px 12px; cursor: pointer; text-align: left; font-size: 12.5px"
                @click="jumpDomain(c.type === 'COOLING' ? 'mind' : c.domain)"
              >
                <div class="flex-row" style="gap: 6px; min-width: 0">
                  <NTag size="tiny" type="info" :bordered="false">{{ c.tag }}</NTag>
                  <span style="overflow: hidden; text-overflow: ellipsis; white-space: nowrap">{{ c.title }}</span>
                </div>
                <span class="muted tnum" style="flex-shrink: 0; margin-left: 8px">
                  {{ c.daysLeft === 0 ? '今天' : c.daysLeft < 0 ? `已过${Math.abs(c.daysLeft)}天` : `${c.daysLeft}天后` }}
                </span>
              </button>
            </div>
          </div>
        </template>

        <!-- Tab 2: 已完成历史 -->
        <template v-else>
          <NEmpty v-if="doneReminders.length === 0" description="暂无已完成的提醒记录" style="padding: 24px 0" />
          <div v-else style="display: flex; flex-direction: column; gap: 8px">
            <div
              v-for="r in doneReminders"
              :key="r.id"
              class="panel-soft flex-between"
              style="padding: 10px 12px"
            >
              <div style="min-width: 0">
                <div style="font-size: 13.5px; text-decoration: line-through; color: var(--ink-3)">
                  {{ r.title }}
                </div>
                <div class="muted tnum" style="font-size: 12px">{{ catLabel(r.category) }} · {{ r.remindDate || '无日期' }}</div>
              </div>
              <div class="flex-row" style="gap: 4px; flex-shrink: 0">
                <NButton size="tiny" @click="emit('complete-reminder', r.id)">恢复</NButton>
                <NButton size="tiny" quaternary type="error" @click="emit('delete-reminder', r.id)">删除</NButton>
              </div>
            </div>
          </div>
        </template>
      </div>
    </NDrawerContent>
  </NDrawer>

  <!-- 新增 / 编辑提醒与备忘弹窗 -->
  <NModal
    v-model:show="showModal"
    preset="card"
    :title="editingId ? '编辑提醒 / 备忘' : '新建提醒 / 备忘'"
    style="width: min(560px, 95vw)"
  >
    <div style="display: flex; flex-direction: column; gap: 12px">
      <div>
        <label class="field-label">提醒 / 备忘标题 *</label>
        <NInput v-model:value="form.title" placeholder="例如：带医保卡去复查 / 换电动牙刷头 / 重要证件备忘" />
      </div>

      <div class="grid-3">
        <div>
          <label class="field-label">分类</label>
          <NSelect v-model:value="form.category" :options="categoryOptions" />
        </div>
        <div>
          <label class="field-label">重复周期</label>
          <NSelect v-model:value="form.repeatRule" :options="repeatOptions" />
        </div>
        <div>
          <label class="field-label">优先级</label>
          <NSelect v-model:value="form.priority" :options="priorityOptions" />
        </div>
      </div>

      <div class="grid-3">
        <div>
          <label class="field-label">提醒日期（留空为常驻备忘）</label>
          <input v-model="form.remindDate" type="date" class="field" />
        </div>
        <div>
          <label class="field-label">具体时间（可选）</label>
          <input v-model="form.remindTime" type="time" class="field" />
        </div>
        <div>
          <label class="field-label">置顶显示</label>
          <div style="padding-top: 6px">
            <NSwitch v-model:value="form.pinned" />
          </div>
        </div>
      </div>

      <div>
        <label class="field-label">详细备忘内容 / 注意事项</label>
        <NInput
          v-model:value="form.content"
          type="textarea"
          :rows="4"
          placeholder="写下清单、要问医生的问题、需要带的证件或办理步骤..."
        />
      </div>

      <div>
        <label class="field-label">相关截图 / 附件（支持 PNG/JPG/WEBP/PDF）</label>
        <div class="flex-row" style="gap: 8px; flex-wrap: wrap">
          <label class="panel-soft" style="padding: 6px 12px; cursor: pointer; font-size: 12.5px">
            {{ uploading ? '上传中...' : '+ 上传附件' }}
            <input
              type="file"
              accept=".png,.jpg,.jpeg,.webp,.gif,.pdf"
              style="display: none"
              :disabled="uploading"
              @change="handleFileUpload"
            />
          </label>
          <NTag
            v-for="(url, idx) in form.attachments"
            :key="idx"
            size="small"
            closable
            @close="removeAttachment(idx)"
          >
            附件 {{ idx + 1 }}
          </NTag>
        </div>
      </div>

      <div class="modal-actions">
        <NButton @click="showModal = false">取消</NButton>
        <NButton type="primary" :disabled="!form.title.trim()" @click="submitForm">保存提醒</NButton>
      </div>
    </div>
  </NModal>
</template>
