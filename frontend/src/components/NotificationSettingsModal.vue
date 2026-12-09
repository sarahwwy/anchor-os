<script setup>
import { computed, ref, watch } from 'vue'
import {
  NAlert,
  NButton,
  NEmpty,
  NInput,
  NInputNumber,
  NModal,
  NSwitch,
  NTab,
  NTabs,
  NTag,
  useMessage,
} from 'naive-ui'
import { api } from '../api/client'

const props = defineProps({
  show: { type: Boolean, default: false },
})

const emit = defineEmits(['update:show'])

const message = useMessage()
const activeTab = ref('channels')
const loading = ref(false)
const pushing = ref(false)
const testingId = ref(null)

const channelTypes = ref([])
const channels = ref([])
const logs = ref([])

const reservedTypes = computed(() => channelTypes.value.filter((t) => !t.available))

async function loadData() {
  loading.value = true
  try {
    const [tData, cData, lData] = await Promise.all([
      api.listNotificationTypes(),
      api.listNotificationChannels(),
      api.listNotificationLogs(),
    ])
    channelTypes.value = tData || []
    channels.value = cData || []
    logs.value = lData || []
  } catch (err) {
    message.error(err.message || '加载推送配置失败')
  } finally {
    loading.value = false
  }
}

watch(
  () => props.show,
  (val) => {
    if (val) {
      loadData()
    }
  }
)

// ==================== Add / Edit Channel Modal ====================
const showFormModal = ref(false)
const editingId = ref(null)
const saving = ref(false)
const form = ref({
  channelType: 'FEISHU',
  name: '',
  enabled: true,
  dailyBriefingEnabled: true,
  briefingTime: '08:30',
  alertPushEnabled: true,
  // Feishu fields
  webhookUrl: '',
  secret: '',
  // Email fields
  smtpHost: 'smtp.qq.com',
  smtpPort: 465,
  ssl: true,
  username: '',
  password: '',
  fromEmail: '',
  toEmail: '',
})

const smtpPresets = [
  { label: 'QQ 邮箱', host: 'smtp.qq.com', port: 465, ssl: true },
  { label: '163 邮箱', host: 'smtp.163.com', port: 465, ssl: true },
  { label: 'Gmail', host: 'smtp.gmail.com', port: 587, ssl: false },
  { label: 'Outlook', host: 'smtp.office365.com', port: 587, ssl: false },
]

function applySmtpPreset(p) {
  form.value.smtpHost = p.host
  form.value.smtpPort = p.port
  form.value.ssl = p.ssl
}

function openCreate(type) {
  editingId.value = null
  form.value = {
    channelType: type,
    name: type === 'FEISHU' ? '个人飞书管家机器人' : '个人邮箱晨报',
    enabled: true,
    dailyBriefingEnabled: true,
    briefingTime: '08:30',
    alertPushEnabled: true,
    webhookUrl: '',
    secret: '',
    smtpHost: 'smtp.qq.com',
    smtpPort: 465,
    ssl: true,
    username: '',
    password: '',
    fromEmail: '',
    toEmail: '',
  }
  showFormModal.value = true
}

function openEdit(ch) {
  editingId.value = ch.id
  const cfg = ch.config || {}
  form.value = {
    channelType: ch.channelType,
    name: ch.name || '',
    enabled: ch.enabled ?? true,
    dailyBriefingEnabled: ch.dailyBriefingEnabled ?? true,
    briefingTime: ch.briefingTime || '08:30',
    alertPushEnabled: ch.alertPushEnabled ?? true,
    webhookUrl: cfg.webhookUrl || '',
    secret: cfg.secret || '',
    smtpHost: cfg.smtpHost || 'smtp.qq.com',
    smtpPort: Number(cfg.smtpPort || 465),
    ssl: cfg.ssl !== false,
    username: cfg.username || '',
    password: cfg.password || '',
    fromEmail: cfg.fromEmail || '',
    toEmail: cfg.toEmail || '',
  }
  showFormModal.value = true
}

async function submitForm() {
  if (!form.value.name.trim()) {
    message.warning('请填写渠道名称')
    return
  }
  const config =
    form.value.channelType === 'FEISHU'
      ? {
          webhookUrl: form.value.webhookUrl.trim(),
          secret: form.value.secret.trim(),
        }
      : {
          smtpHost: form.value.smtpHost.trim(),
          smtpPort: Number(form.value.smtpPort || 465),
          ssl: Boolean(form.value.ssl),
          username: form.value.username.trim(),
          password: form.value.password.trim(),
          fromEmail: form.value.fromEmail.trim() || form.value.username.trim(),
          toEmail: form.value.toEmail.trim(),
        }

  saving.value = true
  try {
    const payload = {
      channelType: form.value.channelType,
      name: form.value.name.trim(),
      enabled: form.value.enabled,
      dailyBriefingEnabled: form.value.dailyBriefingEnabled,
      briefingTime: form.value.briefingTime || '08:30',
      alertPushEnabled: form.value.alertPushEnabled,
      config,
    }
    if (editingId.value) {
      await api.updateNotificationChannel(editingId.value, payload)
      message.success('推送渠道已更新')
    } else {
      await api.createNotificationChannel(payload)
      message.success('推送渠道已创建')
    }
    showFormModal.value = false
    await loadData()
  } catch (err) {
    message.error(err.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function toggleChannelEnabled(ch, val) {
  try {
    await api.updateNotificationChannel(ch.id, {
      channelType: ch.channelType,
      name: ch.name,
      enabled: val,
      dailyBriefingEnabled: ch.dailyBriefingEnabled,
      briefingTime: ch.briefingTime,
      alertPushEnabled: ch.alertPushEnabled,
    })
    await loadData()
  } catch (err) {
    message.error(err.message)
  }
}

async function handleDelete(id) {
  try {
    await api.deleteNotificationChannel(id)
    message.success('已删除推送渠道')
    await loadData()
  } catch (err) {
    message.error(err.message)
  }
}

async function handleTest(ch, dryRun) {
  testingId.value = ch.id
  try {
    const log = await api.testNotificationChannel(ch.id, dryRun)
    if (log.status === 'SUCCESS' || log.status === 'DRY_RUN') {
      message.success(log.detail || '测试完成')
    } else {
      message.error(log.detail || '推送失败')
    }
    await loadData()
  } catch (err) {
    message.error(err.message)
  } finally {
    testingId.value = null
  }
}

async function handlePushBriefing(dryRun) {
  pushing.value = true
  try {
    const res = await api.pushBriefingNow(dryRun)
    if (!res || res.length === 0) {
      message.warning('当前没有启用的「每日晨报」推送渠道，请先添加并开启')
    } else {
      const okCount = res.filter((x) => x.status === 'SUCCESS' || x.status === 'DRY_RUN').length
      message.success(
        dryRun
          ? `模拟推送完成：${okCount}/${res.length} 个渠道校验通过`
          : `今日晨报已发送：成功 ${okCount}/${res.length} 个渠道`
      )
      await loadData()
    }
  } catch (err) {
    message.error(err.message)
  } finally {
    pushing.value = false
  }
}

function typeLabel(t) {
  return { FEISHU: '飞书机器人', EMAIL: '邮件 SMTP' }[t] || t
}

function statusTagType(s) {
  return { SUCCESS: 'success', DRY_RUN: 'info', FAILED: 'error' }[s] || 'default'
}

function statusLabel(s) {
  return { SUCCESS: '发送成功', DRY_RUN: '模拟通过', FAILED: '发送失败' }[s] || s || '未发送'
}

function eventLabel(e) {
  return { TEST: '连通测试', DAILY_BRIEFING: '每日晨报', ALERT: '紧急预警' }[e] || e
}

function formatTime(iso) {
  if (!iso) return ''
  const d = new Date(iso)
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getMonth() + 1}/${d.getDate()} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}
</script>

<template>
  <NModal
    :show="show"
    preset="card"
    title="外部主动推送通道 · 飞书与邮件"
    style="width: min(720px, 95vw)"
    @update:show="(v) => emit('update:show', v)"
  >
    <div style="display: flex; flex-direction: column; gap: 16px">
      <div class="flex-between" style="gap: 10px; flex-wrap: wrap">
        <NTabs v-model:value="activeTab" type="segment" size="small" style="width: 260px">
          <NTab name="channels">推送渠道 ({{ channels.length }})</NTab>
          <NTab name="logs">发送日志 ({{ logs.length }})</NTab>
        </NTabs>

        <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
          <NButton size="small" type="primary" secondary @click="openCreate('FEISHU')">+ 添加飞书</NButton>
          <NButton size="small" type="primary" secondary @click="openCreate('EMAIL')">+ 添加邮件</NButton>
          <NButton size="small" :loading="pushing" @click="handlePushBriefing(false)">立即推送晨报</NButton>
          <NButton size="small" quaternary :loading="pushing" @click="handlePushBriefing(true)">模拟推送</NButton>
        </div>
      </div>

      <!-- Tab 1: 已配置推送渠道 -->
      <div v-if="activeTab === 'channels'" style="display: flex; flex-direction: column; gap: 12px">
        <NAlert type="info" :bordered="false">
          后台每分钟自动巡检预设的「每日晨报时间」，到点会将你的核心主线、今日服药、7日内提醒与管家预警直接推送到飞书或邮箱。
        </NAlert>

        <NEmpty
          v-if="!loading && channels.length === 0"
          description="尚未配置任何外部推送渠道，点击右上角添加飞书机器人或邮箱"
          style="padding: 20px 0"
        />

        <div v-else style="display: flex; flex-direction: column; gap: 10px">
          <div
            v-for="ch in channels"
            :key="ch.id"
            class="panel-soft"
            style="padding: 12px 14px; display: flex; flex-direction: column; gap: 8px"
          >
            <div class="flex-between" style="gap: 10px; flex-wrap: wrap">
              <div class="flex-row" style="gap: 8px; flex-wrap: wrap">
                <NTag size="small" :type="ch.channelType === 'FEISHU' ? 'info' : 'warning'" :bordered="false">
                  {{ typeLabel(ch.channelType) }}
                </NTag>
                <strong style="font-size: 14px">{{ ch.name }}</strong>
                <NTag v-if="ch.lastStatus" size="tiny" :type="statusTagType(ch.lastStatus)" :bordered="false">
                  {{ statusLabel(ch.lastStatus) }}
                </NTag>
              </div>

              <div class="flex-row" style="gap: 8px">
                <NSwitch :value="ch.enabled" size="small" @update:value="(v) => toggleChannelEnabled(ch, v)" />
                <NButton size="tiny" secondary :loading="testingId === ch.id" @click="handleTest(ch, true)">
                  模拟测试
                </NButton>
                <NButton size="tiny" type="primary" secondary :loading="testingId === ch.id" @click="handleTest(ch, false)">
                  真实发送
                </NButton>
                <NButton size="tiny" quaternary @click="openEdit(ch)">编辑</NButton>
                <NButton size="tiny" quaternary @click="handleDelete(ch.id)">删除</NButton>
              </div>
            </div>

            <div class="muted tnum" style="font-size: 12px; display: flex; gap: 14px; flex-wrap: wrap">
              <span>每日晨报：{{ ch.dailyBriefingEnabled ? `开启 (${ch.briefingTime})` : '关闭' }}</span>
              <span v-if="ch.channelType === 'FEISHU' && ch.config?.webhookUrl">
                Webhook：{{ ch.config.webhookUrl.slice(0, 42) }}...
              </span>
              <span v-if="ch.channelType === 'EMAIL' && ch.config?.toEmail">
                收件箱：{{ ch.config.toEmail }} ({{ ch.config.smtpHost }})
              </span>
              <span v-if="ch.lastSentAt">最近发送：{{ formatTime(ch.lastSentAt) }}</span>
            </div>
            <div v-if="ch.lastError" style="font-size: 12px; color: var(--err-ink)">
              最近报错：{{ ch.lastError }}
            </div>
          </div>
        </div>

        <!-- 预留多渠道扩展架构说明 -->
        <div
          v-if="reservedTypes.length > 0"
          style="padding-top: 10px; border-top: 1px solid var(--line); display: flex; flex-direction: column; gap: 6px"
        >
          <span class="muted" style="font-size: 12px">已预留可插拔渠道扩展槽位（后端实现 NotificationSender 即可即插即用）：</span>
          <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
            <NTag v-for="rt in reservedTypes" :key="rt.type" size="small" :bordered="false">
              {{ rt.name }} · 预留
            </NTag>
          </div>
        </div>
      </div>

      <!-- Tab 2: 最近发送日志 -->
      <div v-else style="display: flex; flex-direction: column; gap: 8px; max-height: 420px; overflow-y: auto">
        <NEmpty v-if="logs.length === 0" description="暂无推送发送日志" style="padding: 24px 0" />
        <div
          v-for="lg in logs"
          :key="lg.id"
          class="panel-soft"
          style="padding: 10px 12px; display: flex; flex-direction: column; gap: 4px"
        >
          <div class="flex-between" style="gap: 8px">
            <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
              <NTag size="tiny" :type="statusTagType(lg.status)" :bordered="false">{{ statusLabel(lg.status) }}</NTag>
              <NTag size="tiny" :bordered="false">{{ eventLabel(lg.eventType) }}</NTag>
              <strong style="font-size: 13px">{{ lg.channelName }}</strong>
            </div>
            <span class="muted tnum" style="font-size: 11.5px">{{ formatTime(lg.sentAt) }}</span>
          </div>
          <div style="font-size: 12.5px">{{ lg.title }}</div>
          <div v-if="lg.detail" class="muted" style="font-size: 12px">{{ lg.detail }}</div>
        </div>
      </div>
    </div>

    <!-- 新增 / 编辑推送渠道子弹窗 -->
    <NModal
      v-model:show="showFormModal"
      preset="card"
      :title="`${editingId ? '编辑' : '添加'}${form.channelType === 'FEISHU' ? '飞书机器人' : 'SMTP 邮件'}推送渠道`"
      style="width: min(560px, 94vw)"
    >
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div class="grid-2">
          <div>
            <label class="field-label">渠道名称 *</label>
            <NInput v-model:value="form.name" maxlength="80" placeholder="例如：个人飞书管家群" />
          </div>
          <div>
            <label class="field-label">每日晨报定时（HH:mm）</label>
            <input v-model="form.briefingTime" type="time" class="field" />
          </div>
        </div>

        <div class="flex-row" style="gap: 20px; flex-wrap: wrap">
          <div class="flex-row" style="gap: 8px">
            <NSwitch v-model:value="form.enabled" size="small" />
            <span style="font-size: 13px">启用该渠道</span>
          </div>
          <div class="flex-row" style="gap: 8px">
            <NSwitch v-model:value="form.dailyBriefingEnabled" size="small" />
            <span style="font-size: 13px">定时推送每日晨报</span>
          </div>
          <div class="flex-row" style="gap: 8px">
            <NSwitch v-model:value="form.alertPushEnabled" size="small" />
            <span style="font-size: 13px">允许推送紧急预警</span>
          </div>
        </div>

        <!-- 飞书专属配置 -->
        <template v-if="form.channelType === 'FEISHU'">
          <div>
            <label class="field-label">飞书自定义机器人 Webhook 地址 *</label>
            <NInput
              v-model:value="form.webhookUrl"
              placeholder="https://open.feishu.cn/open-apis/bot/v2/hook/xxxxxxxx"
            />
          </div>
          <div>
            <label class="field-label">签名校验 Secret（可选，开启飞书加签时填写）</label>
            <NInput
              v-model:value="form.secret"
              type="password"
              show-password-on="click"
              placeholder="未开启加签可留空；编辑时留空或保留 ****** 将维持原密钥"
            />
          </div>
        </template>

        <!-- SMTP 邮件专属配置 -->
        <template v-else>
          <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
            <span class="muted" style="font-size: 12px">常用邮箱一键填入：</span>
            <NButton v-for="p in smtpPresets" :key="p.label" size="tiny" secondary @click="applySmtpPreset(p)">
              {{ p.label }}
            </NButton>
          </div>
          <div class="grid-2">
            <div>
              <label class="field-label">SMTP 服务器 *</label>
              <NInput v-model:value="form.smtpHost" placeholder="smtp.qq.com" />
            </div>
            <div class="flex-row" style="gap: 10px; align-items: flex-end">
              <div style="flex: 1">
                <label class="field-label">端口</label>
                <NInputNumber v-model:value="form.smtpPort" :min="1" :max="65535" style="width: 100%" />
              </div>
              <div class="flex-row" style="gap: 6px; padding-bottom: 6px">
                <NSwitch v-model:value="form.ssl" size="small" />
                <span style="font-size: 12.5px">SSL</span>
              </div>
            </div>
          </div>
          <div class="grid-2">
            <div>
              <label class="field-label">发件账号（SMTP 用户名）*</label>
              <NInput v-model:value="form.username" placeholder="yourname@qq.com" />
            </div>
            <div>
              <label class="field-label">SMTP 授权码 / 密码 *</label>
              <NInput
                v-model:value="form.password"
                type="password"
                show-password-on="click"
                placeholder="邮箱客户端授权码（脱敏存储）"
              />
            </div>
          </div>
          <div class="grid-2">
            <div>
              <label class="field-label">发件人地址（留空同发件账号）</label>
              <NInput v-model:value="form.fromEmail" placeholder="可选" />
            </div>
            <div>
              <label class="field-label">收件人邮箱 *</label>
              <NInput v-model:value="form.toEmail" placeholder="接收晨报的邮箱地址" />
            </div>
          </div>
        </template>

        <div class="modal-actions">
          <NButton @click="showFormModal = false">取消</NButton>
          <NButton type="primary" :loading="saving" @click="submitForm">保存渠道</NButton>
        </div>
      </div>
    </NModal>
  </NModal>
</template>
