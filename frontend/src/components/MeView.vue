<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { NButton, NSwitch, NTag, useMessage } from 'naive-ui'
import { getAuthToken } from '../api/client'
import { getApiBaseUrl, resolveApiUrl } from '../utils/mobile'
import PortalNoticesFeedbackModal from './PortalNoticesFeedbackModal.vue'

const props = defineProps({
  theme: { type: String, required: true },
  accent: { type: String, required: true },
  summary: { type: Object, required: true },
  goal: { type: Object, required: true },
  latestNetWorthLabel: { type: String, default: '-' },
  currentUser: { type: Object, default: null },
  authRequired: { type: Boolean, default: false },
})

const emit = defineEmits([
  'toggle-theme',
  'set-accent',
  'open-notify-settings',
  'open-rules-modal',
  'open-butler-chat',
  'open-module',
  'open-goal-modal',
  'open-auth',
  'open-change-password',
  'logout',
  'open-admin-users',
  'open-server-config',
])

const message = useMessage()
const deferredInstallPrompt = ref(null)
const isStandalonePwa = ref(false)
const showPortalModal = ref(false)
const portalModalTab = ref('announcements')
const currentServerBase = computed(() => getApiBaseUrl() || '默认同源（自动连接）')

function openPortalModal(tab = 'announcements') {
  portalModalTab.value = tab
  showPortalModal.value = true
}

function enterAdminConsole() {
  window.location.hash = '#/admin/analytics-modules'
}

const avatarLetter = computed(() => {
  const n = props.currentUser?.displayName || props.currentUser?.username || 'A'
  return n.slice(0, 1).toUpperCase()
})

function onBeforeInstallPrompt(e) {
  e.preventDefault()
  deferredInstallPrompt.value = e
}

async function triggerPwaInstall() {
  if (deferredInstallPrompt.value) {
    deferredInstallPrompt.value.prompt()
    const choice = await deferredInstallPrompt.value.userChoice
    if (choice?.outcome === 'accepted') {
      message.success('已添加到主屏幕')
    }
    deferredInstallPrompt.value = null
    return
  }
  message.info('请在手机浏览器菜单中选择「添加到主屏幕」即可像原生 App 一样全屏打开 AnchorOS')
}

function downloadBackup() {
  const token = getAuthToken()
  const rawPath = token ? `/api/export/backup?token=${encodeURIComponent(token)}` : '/api/export/backup'
  window.open(resolveApiUrl(rawPath), '_blank')
}

onMounted(() => {
  isStandalonePwa.value =
    window.matchMedia?.('(display-mode: standalone)').matches || window.navigator?.standalone === true
  window.addEventListener('beforeinstallprompt', onBeforeInstallPrompt)
})

onBeforeUnmount(() => {
  window.removeEventListener('beforeinstallprompt', onBeforeInstallPrompt)
})
</script>

<template>
  <div class="me-wrap">
    <!-- 个人头部卡片 -->
    <div class="me-profile-card">
      <div class="me-avatar">{{ avatarLetter }}</div>
      <div style="flex: 1; min-width: 0">
        <div class="flex-row" style="gap: 6px; align-items: center; flex-wrap: wrap">
          <div class="me-name">{{ currentUser ? currentUser.displayName : 'AnchorOS 个人空间' }}</div>
          <NTag
            v-if="currentUser"
            size="tiny"
            :type="currentUser.role === 'ADMIN' ? 'warning' : 'success'"
            :bordered="false"
          >
            {{ currentUser.role === 'ADMIN' ? '管理员' : '独立空间' }}
          </NTag>
          <NTag v-else size="tiny" :bordered="false">本地免登录模式</NTag>
        </div>
        <div class="me-sub">
          <template v-if="currentUser">@{{ currentUser.username }} · </template>
          当前主线：{{ goal.title || '暂未设定' }} · 第 {{ summary.mainlineDays || 1 }} 天
        </div>
      </div>
      <NButton size="small" secondary @click="emit('open-goal-modal')">调整主线</NButton>
    </div>

    <!-- 3 项清爽核心指标 -->
    <div class="me-stats">
      <div class="me-stat-box" @click="emit('open-module', 'work/milestones')">
        <div class="me-stat-val tnum">{{ summary.milestonePercent || 0 }}%</div>
        <div class="me-stat-lbl">主线进度</div>
      </div>
      <div class="me-stat-box" @click="emit('open-module', 'life/habits')">
        <div class="me-stat-val tnum">{{ summary.todayHabitsDone || 0 }}/{{ summary.totalHabits || 0 }}</div>
        <div class="me-stat-lbl">今日习惯</div>
      </div>
      <div class="me-stat-box" @click="emit('open-module', 'finance/snapshots')">
        <div class="me-stat-val tnum">{{ latestNetWorthLabel }}</div>
        <div class="me-stat-lbl">净资产安全垫</div>
      </div>
    </div>

    <!-- 账号与多用户空间 (Stage C + V4.0 Web 管理端入口 + iOS 服务器配置) -->
    <div class="me-group">
      <div class="me-group-title">账号、公告与管理控制台</div>
      <div class="me-group-card">
        <button type="button" class="me-row clickable" @click="emit('open-auth', 'login')">
          <div>
            <div class="me-row-title">👤 {{ currentUser ? '切换账号 / 注册新空间' : '登录或注册独立账号' }}</div>
            <div class="me-row-desc">
              {{ currentUser ? `当前已登录 @${currentUser.username}，数据与其他用户隔离` : '开启多用户数据隔离，或用管理员账号管理成员' }}
            </div>
          </div>
          <span class="me-arrow">›</span>
        </button>

        <button type="button" class="me-row clickable" @click="emit('open-server-config')">
          <div>
            <div class="me-row-title">🌐 后端服务器地址（手机 App 同步）</div>
            <div class="me-row-desc">当前：{{ currentServerBase }}</div>
          </div>
          <span class="me-arrow">›</span>
        </button>

        <button type="button" class="me-row clickable" @click="enterAdminConsole">
          <div>
            <div class="me-row-title">🖥️ 进入 Web 管理端（运营控制台）</div>
            <div class="me-row-desc">
              账号、公告、反馈、操作日志、健康标准、收支分类、习惯模板与数据分析看板（仅管理员）
            </div>
          </div>
          <span class="me-arrow">›</span>
        </button>

        <button type="button" class="me-row clickable" @click="openPortalModal('announcements')">
          <div>
            <div class="me-row-title">📢 系统公告与意见反馈</div>
            <div class="me-row-desc">查看平台最新公告，或向管理员提交使用反馈并查看回复</div>
          </div>
          <span class="me-arrow">›</span>
        </button>

        <button v-if="currentUser" type="button" class="me-row clickable" @click="emit('open-change-password')">
          <div>
            <div class="me-row-title">🔑 修改登录密码</div>
            <div class="me-row-desc">定期更新密码，保护你的个人健康与财务档案</div>
          </div>
          <span class="me-arrow">›</span>
        </button>

        <button
          v-if="currentUser && currentUser.role === 'ADMIN'"
          type="button"
          class="me-row clickable"
          @click="emit('open-admin-users')"
        >
          <div>
            <div class="me-row-title">🛡️ 快捷用户与权限管理</div>
            <div class="me-row-desc">弹窗快速新增成员、调整角色或停用账号</div>
          </div>
          <span class="me-arrow">›</span>
        </button>

        <button type="button" class="me-row clickable" @click="triggerPwaInstall">
          <div>
            <div class="me-row-title">📱 添加到手机桌面（PWA）</div>
            <div class="me-row-desc">
              {{ isStandalonePwa ? '当前已处于桌面独立 App 模式' : deferredInstallPrompt ? '点击立即安装到主屏幕，像原生 App 一样打开' : '支持 iOS / Android 浏览器「添加到主屏幕」全屏使用' }}
            </div>
          </div>
          <span class="me-arrow">›</span>
        </button>

        <button v-if="currentUser" type="button" class="me-row clickable" @click="emit('logout')">
          <div>
            <div class="me-row-title" style="color: var(--danger-ink)">🚪 退出当前账号</div>
            <div class="me-row-desc">
              {{ authRequired ? '退出后需重新登录方可访问工作台' : '退出后返回本地默认空间' }}
            </div>
          </div>
          <span class="me-arrow">›</span>
        </button>
      </div>
    </div>

    <!-- 外观与偏好 -->
    <div class="me-group">
      <div class="me-group-title">外观与偏好</div>
      <div class="me-group-card">
        <div class="me-row">
          <div>
            <div class="me-row-title">深色模式</div>
            <div class="me-row-desc">夜间阅读更柔和护眼</div>
          </div>
          <NSwitch :value="theme === 'dark'" @update:value="emit('toggle-theme')" />
        </div>
        <div class="me-row">
          <div>
            <div class="me-row-title">界面主色调</div>
            <div class="me-row-desc">切换清朗绿或暖煦橙风格</div>
          </div>
          <div style="display: flex; gap: 6px">
            <NButton
              size="tiny"
              :type="accent === 'blue' ? 'primary' : 'default'"
              :secondary="accent !== 'blue'"
              @click="emit('set-accent', 'blue')"
            >
              清朗绿
            </NButton>
            <NButton
              size="tiny"
              :type="accent === 'warm' ? 'primary' : 'default'"
              :secondary="accent !== 'warm'"
              @click="emit('set-accent', 'warm')"
            >
              暖煦橙
            </NButton>
          </div>
        </div>
      </div>
    </div>

    <!-- 管家与数据 -->
    <div class="me-group">
      <div class="me-group-title">管家与数据主权</div>
      <div class="me-group-card">
        <button type="button" class="me-row clickable" @click="emit('open-notify-settings')">
          <div>
            <div class="me-row-title">🔔 外部定时推送（飞书 / 邮件）</div>
            <div class="me-row-desc">配置每日晨报定时推送渠道与测试发送</div>
          </div>
          <span class="me-arrow">›</span>
        </button>
        <button type="button" class="me-row clickable" @click="emit('open-rules-modal')">
          <div>
            <div class="me-row-title">⚙️ 管家巡检规则与执行日志</div>
            <div class="me-row-desc">自由开关 14 类自动巡检规则、自定义阈值天数与查看巡检日志</div>
          </div>
          <span class="me-arrow">›</span>
        </button>
        <button type="button" class="me-row clickable" @click="emit('open-butler-chat')">
          <div>
            <div class="me-row-title">✨ AI 管家模型与隐私开关</div>
            <div class="me-row-desc">支持纯本地零 Key 模式或接入 DeepSeek / Ollama</div>
          </div>
          <span class="me-arrow">›</span>
        </button>
        <button type="button" class="me-row clickable" @click="emit('open-module', 'review/almanac')">
          <div>
            <div class="me-row-title">📖 跨领域人生年鉴</div>
            <div class="me-row-desc">按年回顾完成任务、运动、阅读、旅行与收支</div>
          </div>
          <span class="me-arrow">›</span>
        </button>
        <button type="button" class="me-row clickable" @click="downloadBackup">
          <div>
            <div class="me-row-title">💾 一键导出全量 JSON 备份</div>
            <div class="me-row-desc">本地数据主权，随时导出全部 30+ 业务表</div>
          </div>
          <span class="me-arrow">›</span>
        </button>
      </div>
    </div>

    <PortalNoticesFeedbackModal v-model:show="showPortalModal" :initial-tab="portalModalTab" />
  </div>
</template>

<style scoped>
.me-wrap {
  max-width: 720px;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.me-profile-card {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 20px;
  border-radius: 18px;
  background: var(--bg-surface);
  border: 1px solid var(--line);
  box-shadow: var(--shadow-card);
}
.me-avatar {
  width: 52px;
  height: 52px;
  border-radius: 16px;
  background: linear-gradient(135deg, var(--brand), #2b7ff7);
  color: #fff;
  font-size: 22px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.me-name {
  font-size: 17px;
  font-weight: 700;
}
.me-sub {
  font-size: 12.5px;
  color: var(--ink-3);
  margin-top: 3px;
}
.me-stats {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
}
.me-stat-box {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 16px;
  padding: 16px 12px;
  text-align: center;
  cursor: pointer;
  box-shadow: var(--shadow-card);
  transition: transform 0.14s ease;
}
.me-stat-box:hover {
  transform: translateY(-1px);
}
.me-stat-val {
  font-size: 20px;
  font-weight: 700;
  color: var(--ink-1);
}
.me-stat-lbl {
  font-size: 12px;
  color: var(--ink-3);
  margin-top: 4px;
}
.me-group {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.me-group-title {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ink-3);
  padding-left: 4px;
}
.me-group-card {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 16px;
  overflow: hidden;
  box-shadow: var(--shadow-card);
}
.me-row {
  width: 100%;
  border: none;
  background: transparent;
  color: inherit;
  text-align: left;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding: 14px 18px;
  border-bottom: 1px solid var(--line);
}
.me-row:last-child {
  border-bottom: none;
}
.me-row.clickable {
  cursor: pointer;
}
.me-row.clickable:hover {
  background: var(--bg-soft);
}
.me-row-title {
  font-size: 14px;
  font-weight: 500;
}
.me-row-desc {
  font-size: 12px;
  color: var(--ink-3);
  margin-top: 2px;
}
.me-arrow {
  font-size: 18px;
  color: var(--ink-3);
}
</style>
