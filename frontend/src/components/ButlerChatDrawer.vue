<script setup>
import { nextTick, ref, watch } from 'vue'
import {
  NAlert,
  NButton,
  NDrawer,
  NDrawerContent,
  NInput,
  NModal,
  NSwitch,
  NTag,
  useMessage,
  useThemeVars,
} from 'naive-ui'
import { api } from '../api/client'

const props = defineProps({
  show: { type: Boolean, default: false },
})

const emit = defineEmits(['update:show', 'executed', 'navigate'])

const message = useMessage()
const themeVars = useThemeVars()
const inputText = ref('')
const sending = ref(false)
const executingMap = ref({})
const executedMap = ref({})
const scrollBoxRef = ref(null)

const aiConfig = ref({
  enabled: false,
  providerName: 'DeepSeek',
  apiBaseUrl: 'https://api.deepseek.com/v1',
  apiKey: '',
  hasApiKey: false,
  modelName: 'deepseek-chat',
  shareFinanceData: false,
})

const messages = ref([
  {
    id: 'welcome',
    role: 'assistant',
    mode: 'LOCAL',
    text: '你好，我是你的 AnchorOS 个人管家。\n\n你可以直接向我提问跨模块档案（看病用药、资产订阅、证件到期、人脉生日），或者用自然语言一句话让我帮你建提醒、加书单、记任务——所有写入动作都会先生成草稿卡，经你点击「确认执行」后才会真正落库。',
    actions: [],
  },
])

const starterPrompts = [
  '我最近看病、吃药和证件到期情况怎么样？',
  '帮我查查财务安全垫、固定订阅和重要人脉生日',
  '明天上午9点提醒我带医保卡去复查，顺便把《深度工作》加入想读书单',
  '今日任务：完成本周核心主线复盘；想法：整理个人常用工具清单',
]

async function loadAiConfig() {
  try {
    aiConfig.value = await api.getButlerAiConfig()
  } catch {}
}

watch(
  () => props.show,
  (val) => {
    if (val) {
      loadAiConfig()
    }
  }
)

function scrollToBottom() {
  nextTick(() => {
    if (scrollBoxRef.value) {
      scrollBoxRef.value.scrollTop = scrollBoxRef.value.scrollHeight
    }
  })
}

async function sendMessage(preset = null) {
  const text = (preset ?? inputText.value).trim()
  if (!text || sending.value) return
  if (!preset) {
    inputText.value = ''
  }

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

async function confirmExecute(action) {
  if (executedMap.value[action.id] || executingMap.value[action.id]) return
  executingMap.value = { ...executingMap.value, [action.id]: true }
  try {
    const res = await api.executeButlerAction(action.type, action.payload)
    executedMap.value = { ...executedMap.value, [action.id]: res.summary || '已写入' }
    message.success(res.summary || '已确认并写入系统')
    emit('executed')
  } catch (err) {
    message.error(err.message || '执行动作失败')
  } finally {
    executingMap.value = { ...executingMap.value, [action.id]: false }
  }
}

function handleKeydown(e) {
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault()
    sendMessage()
  }
}

function jumpDomain(domain) {
  emit('update:show', false)
  emit('navigate', domain)
}

// ==================== AI 模型配置弹窗 ====================
const showConfigModal = ref(false)
const savingCfg = ref(false)
const cfgForm = ref({ ...aiConfig.value })

const llmPresets = [
  { label: 'DeepSeek', providerName: 'DeepSeek', apiBaseUrl: 'https://api.deepseek.com/v1', modelName: 'deepseek-chat' },
  { label: '通义千问', providerName: '通义千问', apiBaseUrl: 'https://dashscope.aliyuncs.com/compatible-mode/v1', modelName: 'qwen-plus' },
  { label: 'OpenAI', providerName: 'OpenAI', apiBaseUrl: 'https://api.openai.com/v1', modelName: 'gpt-4o-mini' },
  { label: '本地 Ollama', providerName: 'Ollama', apiBaseUrl: 'http://localhost:11434/v1', modelName: 'qwen2.5:7b' },
]

function openConfigModal() {
  cfgForm.value = { ...aiConfig.value }
  showConfigModal.value = true
}

function applyPreset(p) {
  cfgForm.value.providerName = p.providerName
  cfgForm.value.apiBaseUrl = p.apiBaseUrl
  cfgForm.value.modelName = p.modelName
}

async function submitConfig() {
  savingCfg.value = true
  try {
    aiConfig.value = await api.saveButlerAiConfig({
      enabled: cfgForm.value.enabled,
      providerName: cfgForm.value.providerName,
      apiBaseUrl: cfgForm.value.apiBaseUrl,
      apiKey: cfgForm.value.apiKey,
      modelName: cfgForm.value.modelName,
      shareFinanceData: cfgForm.value.shareFinanceData,
    })
    showConfigModal.value = false
    message.success('AI 管家模型设置已保存')
  } catch (err) {
    message.error(err.message)
  } finally {
    savingCfg.value = false
  }
}
</script>

<template>
  <NDrawer
    :show="show"
    :width="520"
    style="max-width: 96vw"
    placement="right"
    @update:show="(v) => emit('update:show', v)"
  >
    <NDrawerContent closable body-content-style="display: flex; flex-direction: column; height: 100%; padding: 14px 16px;">
      <template #header>
        <div class="flex-between" style="width: 100%; padding-right: 12px; gap: 8px">
          <div class="flex-row" style="gap: 8px">
            <span style="font-weight: 600; font-size: 16px">✨ AnchorOS 个人管家</span>
            <NTag size="small" :type="aiConfig.enabled ? 'success' : 'info'" :bordered="false">
              {{ aiConfig.enabled ? `AI · ${aiConfig.modelName}` : '本地确定性管家' }}
            </NTag>
          </div>
          <NButton size="tiny" secondary @click="openConfigModal">AI 模型设置</NButton>
        </div>
      </template>

      <!-- 快捷提问示例条 -->
      <div
        :style="{
          display: 'flex',
          gap: '6px',
          flexWrap: 'wrap',
          paddingBottom: '10px',
          borderBottom: `1px solid ${themeVars.borderColor}`,
        }"
      >
        <button
          v-for="(q, idx) in starterPrompts"
          :key="idx"
          type="button"
          :style="{
            padding: '5px 10px',
            fontSize: '12px',
            cursor: 'pointer',
            textAlign: 'left',
            borderRadius: '8px',
            border: `1px solid ${themeVars.borderColor}`,
            background: themeVars.actionColor,
            color: themeVars.textColor2,
          }"
          @click="sendMessage(q)"
        >
          {{ q }}
        </button>
      </div>

      <!-- 对话消息流 -->
      <div
        ref="scrollBoxRef"
        style="flex: 1; overflow-y: auto; padding: 14px 2px; display: flex; flex-direction: column; gap: 12px"
      >
        <div
          v-for="m in messages"
          :key="m.id"
          :style="{
            display: 'flex',
            flexDirection: 'column',
            alignItems: m.role === 'user' ? 'flex-end' : 'flex-start',
            gap: '8px',
          }"
        >
          <div
            :style="{
              maxWidth: '90%',
              padding: '10px 13px',
              borderRadius: '10px',
              fontSize: '13.5px',
              lineHeight: 1.6,
              whiteSpace: 'pre-wrap',
              background: m.role === 'user' ? themeVars.primaryColor : themeVars.actionColor,
              color: m.role === 'user' ? '#ffffff' : themeVars.textColor1,
              border: m.role === 'user' ? 'none' : `1px solid ${themeVars.borderColor}`,
            }"
          >
            {{ m.text }}
          </div>

          <!-- Human-in-the-Loop 草稿动作确认卡 -->
          <div
            v-if="m.actions && m.actions.length > 0"
            style="width: 92%; display: flex; flex-direction: column; gap: 8px"
          >
            <div
              v-for="act in m.actions"
              :key="act.id"
              :style="{
                padding: '10px 12px',
                borderRadius: '10px',
                border: `1px solid ${themeVars.primaryColor}`,
                background: themeVars.cardColor,
              }"
            >
              <div class="flex-between" style="gap: 8px; margin-bottom: 4px">
                <div class="flex-row" style="gap: 6px">
                  <NTag size="tiny" type="info" :bordered="false">{{ act.label }}</NTag>
                  <span style="font-size: 13px; font-weight: 600">{{ act.summary }}</span>
                </div>
              </div>

              <div class="flex-between" style="gap: 8px; margin-top: 8px">
                <span class="muted" style="font-size: 12px">
                  {{ executedMap[act.id] ? `✓ ${executedMap[act.id]}` : '待你确认后才会写入数据库' }}
                </span>
                <div class="flex-row" style="gap: 6px">
                  <NButton
                    v-if="executedMap[act.id] && act.targetDomain"
                    size="tiny"
                    quaternary
                    type="primary"
                    @click="jumpDomain(act.targetDomain)"
                  >
                    去查看 →
                  </NButton>
                  <NButton
                    size="tiny"
                    :type="executedMap[act.id] ? 'success' : 'primary'"
                    :secondary="Boolean(executedMap[act.id])"
                    :disabled="Boolean(executedMap[act.id])"
                    :loading="Boolean(executingMap[act.id])"
                    @click="confirmExecute(act)"
                  >
                    {{ executedMap[act.id] ? '已入库 ✓' : '确认执行 ✓' }}
                  </NButton>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 底部输入框 -->
      <div style="padding-top: 10px; border-top: 1px solid var(--line); display: flex; gap: 8px; align-items: flex-end">
        <NInput
          v-model:value="inputText"
          type="textarea"
          :autosize="{ minRows: 1, maxRows: 4 }"
          placeholder="问我看病/证件/订阅/人脉，或一句话建提醒、加书单、记任务（Enter 发送）..."
          @keydown="handleKeydown"
        />
        <NButton type="primary" :loading="sending" :disabled="!inputText.trim()" @click="sendMessage()">
          发送
        </NButton>
      </div>
    </NDrawerContent>

    <!-- AI 外部模型配置弹窗（OpenAI 协议兼容 + 隐私开关） -->
    <NModal v-model:show="showConfigModal" preset="card" title="AI 管家外部模型配置（可选）" style="width: min(540px, 94vw)">
      <div style="display: flex; flex-direction: column; gap: 12px">
        <NAlert type="info" :bordered="false">
          不配置 API Key 时，纯本地确定性管家也能完成全部跨库查询与一句话拆解草稿。开启外部大模型（兼容 OpenAI 协议）可获得更灵活的复杂语义理解。
        </NAlert>

        <div class="flex-between">
          <div class="flex-row" style="gap: 8px">
            <NSwitch v-model:value="cfgForm.enabled" />
            <span style="font-size: 13.5px; font-weight: 500">启用外部大模型增强对话</span>
          </div>
        </div>

        <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
          <span class="muted" style="font-size: 12px">常用服务一键预设：</span>
          <NButton v-for="p in llmPresets" :key="p.label" size="tiny" secondary @click="applyPreset(p)">
            {{ p.label }}
          </NButton>
        </div>

        <div class="grid-2">
          <div>
            <label class="field-label">服务商名称</label>
            <NInput v-model:value="cfgForm.providerName" placeholder="DeepSeek / 通义千问 / Ollama" />
          </div>
          <div>
            <label class="field-label">模型名称 (Model)</label>
            <NInput v-model:value="cfgForm.modelName" placeholder="deepseek-chat / qwen-plus" />
          </div>
        </div>

        <div>
          <label class="field-label">API Base URL（OpenAI 兼容地址）</label>
          <NInput v-model:value="cfgForm.apiBaseUrl" placeholder="https://api.deepseek.com/v1" />
        </div>

        <div>
          <label class="field-label">API Key（本地加密脱敏展示）</label>
          <NInput
            v-model:value="cfgForm.apiKey"
            type="password"
            show-password-on="click"
            placeholder="sk-...（留空或保持 ****** 将维持原密钥）"
          />
        </div>

        <div class="panel-soft flex-between" style="padding: 10px 12px">
          <div>
            <div style="font-size: 13px; font-weight: 500">隐私控制：允许向外部模型发送财务摘要</div>
            <div class="muted" style="font-size: 12px">默认关闭，确保资产净值与账单数据仅保留在本地数据库</div>
          </div>
          <NSwitch v-model:value="cfgForm.shareFinanceData" />
        </div>

        <div class="modal-actions">
          <NButton @click="showConfigModal = false">取消</NButton>
          <NButton type="primary" :loading="savingCfg" @click="submitConfig">保存设置</NButton>
        </div>
      </div>
    </NModal>
  </NDrawer>
</template>
