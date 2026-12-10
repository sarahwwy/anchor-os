<script setup>
import { computed, onMounted, ref } from 'vue'
import { NButton, NCard, NInput, NTag, useMessage } from 'naive-ui'
import { authApi } from '../../api/auth'
import AdminSystemPages from './AdminSystemPages.vue'
import AdminDomainPages from './AdminDomainPages.vue'
import AdminAnalyticsPages from './AdminAnalyticsPages.vue'

const props = defineProps({
  theme: { type: String, default: 'light' },
})

const emit = defineEmits(['exit-admin', 'toggle-theme'])
const message = useMessage()

const checkingAuth = ref(true)
const adminUser = ref(null)
const loginForm = ref({ username: 'admin', password: '' })
const loggingIn = ref(false)
const activeMenu = ref('analytics-modules')
const mobileMenuOpen = ref(false)

const menuGroups = [
  {
    group: '系统管理',
    items: [
      { key: 'users', label: '账号管理', icon: '👥' },
      { key: 'announcements', label: '系统公告', icon: '📢' },
      { key: 'feedbacks', label: '意见反馈', icon: '💬' },
      { key: 'logs', label: '操作日志', icon: '📋' },
    ],
  },
  {
    group: '健康管理',
    items: [
      { key: 'health-records', label: '健康记录', icon: '❤️' },
      { key: 'health-standards', label: '健康标准配置', icon: '🩺' },
    ],
  },
  {
    group: '收支分类管理',
    items: [{ key: 'ledger-categories', label: '收支分类', icon: '🏷️' }],
  },
  {
    group: '习惯模板管理',
    items: [{ key: 'habit-templates', label: '习惯模板', icon: '✨' }],
  },
  {
    group: '数据分析',
    items: [
      { key: 'analytics-users', label: '用户活跃度统计', icon: '👤' },
      { key: 'analytics-modules', label: '模块使用统计', icon: '📊' },
      { key: 'analytics-health', label: '健康数据统计', icon: '💓' },
    ],
  },
  {
    group: '智能联动',
    items: [
      { key: 'rules', label: '联动规则', icon: '⚙️' },
      { key: 'rule-logs', label: '规则执行日志', icon: '🧾' },
    ],
  },
]

const currentMenuLabel = computed(() => {
  for (const g of menuGroups) {
    const found = g.items.find((i) => i.key === activeMenu.value)
    if (found) return found.label
  }
  return '控制台'
})

const isSystemPage = computed(() => ['users', 'announcements', 'feedbacks', 'logs'].includes(activeMenu.value))
const isAnalyticsPage = computed(() => activeMenu.value.startsWith('analytics-'))

function selectMenu(key) {
  activeMenu.value = key
  mobileMenuOpen.value = false
  try {
    window.location.hash = `#/admin/${key}`
  } catch {}
}

function parseInitialMenuFromHash() {
  const hash = window.location.hash || ''
  const m = hash.match(/^#\/admin\/([a-z0-9-]+)/i)
  if (m) {
    const k = m[1]
    for (const g of menuGroups) {
      if (g.items.some((i) => i.key === k)) {
        activeMenu.value = k
        return
      }
    }
  }
}

async function verifyAdminSession() {
  checkingAuth.value = true
  try {
    if (!authApi.getToken()) {
      adminUser.value = null
      return
    }
    const me = await authApi.me()
    if (me && me.role === 'ADMIN') {
      adminUser.value = me
    } else {
      adminUser.value = null
    }
  } catch {
    adminUser.value = null
  } finally {
    checkingAuth.value = false
  }
}

async function submitAdminLogin() {
  if (!loginForm.value.username.trim() || !loginForm.value.password) {
    message.warning('请输入管理员账号与密码')
    return
  }
  loggingIn.value = true
  try {
    const res = await authApi.login({
      username: loginForm.value.username.trim(),
      password: loginForm.value.password,
    })
    if (res.user?.role !== 'ADMIN') {
      message.error('当前账号不是管理员，无法进入 Web 管理控制台')
      return
    }
    authApi.setToken(res.token)
    adminUser.value = res.user
    loginForm.value.password = ''
    message.success(`欢迎进入管理控制台，${res.user.displayName}`)
  } catch (err) {
    message.error(err.message)
  } finally {
    loggingIn.value = false
  }
}

function logoutAdmin() {
  authApi.clearToken()
  adminUser.value = null
  message.info('已退出管理员登录')
}

onMounted(() => {
  parseInitialMenuFromHash()
  verifyAdminSession()
})
</script>

<template>
  <div class="admin-root" :data-theme="theme">
    <!-- 独立管理员登录页 -->
    <div v-if="!checkingAuth && !adminUser" class="admin-login-page">
      <NCard class="admin-login-card" :bordered="true" content-style="padding: 32px 30px;">
        <div style="text-align: center; margin-bottom: 24px">
          <div class="admin-shield-logo">🛡️</div>
          <h2 style="margin: 12px 0 6px; font-size: 22px; font-weight: 700">AnchorOS · 个人综合管理端</h2>
          <p class="muted" style="margin: 0; font-size: 13px">多用户运营配置、数据看板与智能联动控制台</p>
        </div>

        <div style="display: flex; flex-direction: column; gap: 14px">
          <div>
            <label class="field-label">管理员账号</label>
            <NInput v-model:value="loginForm.username" size="large" placeholder="admin" @keyup.enter="submitAdminLogin" />
          </div>
          <div>
            <label class="field-label">密码</label>
            <NInput
              v-model:value="loginForm.password"
              size="large"
              type="password"
              show-password-on="click"
              placeholder="请输入管理员密码"
              @keyup.enter="submitAdminLogin"
            />
          </div>
          <div class="muted" style="font-size: 12px; background: var(--bg-soft); padding: 9px 12px; border-radius: 8px">
            默认内置管理员账号：<code>admin</code> / <code>anchor123</code>
          </div>
          <NButton type="info" size="large" block :loading="loggingIn" @click="submitAdminLogin">
            登录管理控制台
          </NButton>
          <NButton quaternary block @click="emit('exit-admin')">
            ← 返回个人使用端
          </NButton>
        </div>
      </NCard>
    </div>

    <!-- Web 管理控制台主框架（对标参考案例 6 大菜单分组） -->
    <div v-else-if="adminUser" class="admin-shell">
      <aside class="admin-sidebar" :class="{ open: mobileMenuOpen }">
        <div class="admin-brand" @click="selectMenu('analytics-modules')">
          <div class="admin-brand-badge">🛡️</div>
          <div>
            <div style="font-weight: 700; font-size: 15px; line-height: 1.2">个人综合管理</div>
            <div style="font-size: 11px; color: #64748b">AnchorOS Console</div>
          </div>
        </div>

        <nav class="admin-nav">
          <div v-for="grp in menuGroups" :key="grp.group" class="admin-nav-group">
            <div class="admin-nav-group-title">{{ grp.group }}</div>
            <button
              v-for="item in grp.items"
              :key="item.key"
              type="button"
              class="admin-nav-item"
              :class="{ active: activeMenu === item.key }"
              @click="selectMenu(item.key)"
            >
              <span class="admin-nav-icon">{{ item.icon }}</span>
              <span>{{ item.label }}</span>
            </button>
          </div>
        </nav>

        <div class="admin-sidebar-footer">
          <button type="button" class="admin-footer-btn" @click="emit('exit-admin')">
            🏠 返回个人端
          </button>
          <button type="button" class="admin-footer-btn danger" @click="logoutAdmin">
            🚪 退出登录
          </button>
        </div>
      </aside>

      <div v-if="mobileMenuOpen" class="admin-backdrop" @click="mobileMenuOpen = false" />

      <div class="admin-main">
        <header class="admin-header">
          <div class="flex-row" style="gap: 8px; flex-wrap: nowrap; min-width: 0">
            <NButton class="admin-mobile-toggle" size="small" quaternary @click="mobileMenuOpen = !mobileMenuOpen">
              ☰
            </NButton>
            <div class="admin-breadcrumb">
              <span class="muted hide-sm">控制台 &gt; </span>
              <strong>{{ currentMenuLabel }}</strong>
            </div>
          </div>

          <div class="flex-row" style="gap: 8px; flex-wrap: nowrap; flex-shrink: 0">
            <NButton class="hide-sm" size="small" quaternary @click="emit('exit-admin')">切换个人端</NButton>
            <div class="admin-user-pill">
              <div class="admin-user-avatar">{{ (adminUser.displayName || 'A').slice(0, 1).toUpperCase() }}</div>
              <div style="line-height: 1.2">
                <div style="font-size: 13px; font-weight: 600">{{ adminUser.username }}</div>
                <div class="hide-sm" style="font-size: 11px; color: #64748b">管理员</div>
              </div>
              <NTag class="hide-sm" size="tiny" type="info" :bordered="false">ADMIN</NTag>
            </div>
          </div>
        </header>

        <main class="admin-content">
          <AdminSystemPages v-if="isSystemPage" :page="activeMenu" />
          <AdminAnalyticsPages v-else-if="isAnalyticsPage" :page="activeMenu" />
          <AdminDomainPages v-else :page="activeMenu" />
        </main>
      </div>
    </div>
  </div>
</template>

<style>
.admin-root {
  min-height: 100vh;
  background: #f3f6fb;
  color: #0f172a;
}
.admin-root[data-theme='dark'] {
  background: #121519;
  color: #e2e8f0;
}
.admin-login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
  background: linear-gradient(135deg, #eff6ff 0%, #f8fafc 50%, #ecfdf5 100%);
}
.admin-root[data-theme='dark'] .admin-login-page {
  background: linear-gradient(135deg, #111827 0%, #0f172a 100%);
}
.admin-login-card {
  width: min(420px, 94vw);
  border-radius: 18px !important;
  box-shadow: 0 20px 50px rgba(37, 99, 235, 0.12);
}
.admin-shield-logo {
  width: 56px;
  height: 56px;
  margin: 0 auto;
  border-radius: 16px;
  background: linear-gradient(135deg, #2563eb, #3b82f6);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 26px;
  box-shadow: 0 10px 24px rgba(37, 99, 235, 0.25);
}
.admin-shell {
  display: flex;
  min-height: 100vh;
}
.admin-sidebar {
  width: 224px;
  flex-shrink: 0;
  background: #ffffff;
  border-right: 1px solid rgba(15, 23, 42, 0.08);
  display: flex;
  flex-direction: column;
  position: sticky;
  top: 0;
  height: 100vh;
}
.admin-root[data-theme='dark'] .admin-sidebar {
  background: #161a20;
  border-right-color: rgba(255, 255, 255, 0.08);
}
.admin-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 18px 16px 14px;
  cursor: pointer;
}
.admin-brand-badge {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: linear-gradient(135deg, #2563eb, #3b82f6);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
}
.admin-nav {
  flex: 1;
  overflow-y: auto;
  padding: 4px 12px 12px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.admin-nav-group-title {
  font-size: 11.5px;
  color: #94a3b8;
  padding: 2px 10px 4px;
  font-weight: 500;
}
.admin-nav-item {
  width: 100%;
  border: none;
  background: transparent;
  color: inherit;
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 9px 12px;
  border-radius: 10px;
  font-size: 13.5px;
  cursor: pointer;
  text-align: left;
  transition: all 0.14s ease;
}
.admin-nav-item:hover {
  background: rgba(37, 99, 235, 0.07);
}
.admin-nav-item.active {
  background: #2563eb;
  color: #ffffff;
  font-weight: 600;
  box-shadow: 0 6px 14px rgba(37, 99, 235, 0.28);
}
.admin-nav-icon {
  font-size: 15px;
  width: 20px;
  text-align: center;
}
.admin-sidebar-footer {
  padding: 10px 12px 14px;
  border-top: 1px solid rgba(15, 23, 42, 0.06);
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.admin-footer-btn {
  width: 100%;
  border: none;
  background: transparent;
  color: #475569;
  padding: 8px 12px;
  border-radius: 8px;
  text-align: left;
  font-size: 13px;
  cursor: pointer;
}
.admin-footer-btn:hover {
  background: rgba(15, 23, 42, 0.05);
}
.admin-footer-btn.danger {
  color: #dc2626;
}
.admin-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.admin-header {
  height: 58px;
  background: #ffffff;
  border-bottom: 1px solid rgba(15, 23, 42, 0.06);
  padding: 0 22px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  position: sticky;
  top: 0;
  z-index: 20;
}
.admin-root[data-theme='dark'] .admin-header {
  background: #161a20;
  border-bottom-color: rgba(255, 255, 255, 0.08);
}
.admin-breadcrumb {
  font-size: 14px;
}
.admin-user-pill {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 10px 4px 6px;
  border-radius: 999px;
  background: rgba(37, 99, 235, 0.06);
}
.admin-user-avatar {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: #2563eb;
  color: #fff;
  font-weight: 700;
  font-size: 13px;
  display: flex;
  align-items: center;
  justify-content: center;
}
.admin-content {
  padding: 20px 22px 32px;
  max-width: 1440px;
  width: 100%;
  box-sizing: border-box;
}
.admin-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 16px;
}
.admin-page-title {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
}
.admin-toolbar-right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.admin-date-input {
  height: 28px;
  border: 1px solid var(--line);
  border-radius: 8px;
  padding: 0 8px;
  font-size: 12.5px;
  background: var(--bg-surface);
  color: inherit;
}
.admin-table-wrap {
  width: 100%;
  overflow-x: auto;
}
.admin-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13.5px;
}
.admin-table th {
  text-align: left;
  padding: 11px 12px;
  font-weight: 600;
  font-size: 12.5px;
  color: #64748b;
  border-bottom: 1px solid rgba(15, 23, 42, 0.08);
  white-space: nowrap;
}
.admin-table td {
  padding: 12px;
  border-bottom: 1px solid rgba(15, 23, 42, 0.05);
  vertical-align: middle;
}
.admin-table tbody tr:hover {
  background: rgba(37, 99, 235, 0.03);
}
.admin-kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}
.admin-mobile-toggle {
  display: none;
}
.admin-backdrop {
  display: none;
}
@media (max-width: 960px) {
  .admin-kpi-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .admin-mobile-toggle {
    display: inline-flex;
  }
  .admin-sidebar {
    position: fixed;
    left: -240px;
    top: 0;
    z-index: 40;
    transition: left 0.2s ease;
  }
  .admin-sidebar.open {
    left: 0;
  }
  .admin-backdrop {
    display: block;
    position: fixed;
    inset: 0;
    background: rgba(15, 23, 42, 0.35);
    z-index: 30;
  }
}
</style>
