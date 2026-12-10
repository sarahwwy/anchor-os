<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { darkTheme, dateZhCN, NConfigProvider, NMessageProvider, zhCN } from 'naive-ui'
import WorkspaceShell from './components/WorkspaceShell.vue'
import AdminConsoleShell from './components/admin/AdminConsoleShell.vue'
import { initNativeMobileBridge, syncNativeStatusBar } from './utils/mobile'

const theme = ref('light')
const accent = ref('blue')
const isAdminRoute = ref(false)

function syncHashRoute() {
  const hash = window.location.hash || ''
  isAdminRoute.value = hash.startsWith('#/admin')
}

function exitAdminRoute() {
  window.location.hash = '#/'
  syncHashRoute()
}

const naiveTheme = computed(() => (theme.value === 'dark' ? darkTheme : null))

const themeOverrides = computed(() => {
  const isDark = theme.value === 'dark'
  const isWarm = accent.value === 'warm'

  // 清朗模式采用清爽翠绿 + 晴蓝体系；暖煦模式采用柔和暖橙
  const brand = isDark
    ? isWarm
      ? { primary: '#EA8546', hover: '#F2985E', pressed: '#D47337' }
      : { primary: '#18C082', hover: '#2ED194', pressed: '#12A36D' }
    : isWarm
      ? { primary: '#D46522', hover: '#BC5619', pressed: '#A34913' }
      : { primary: '#0EA96E', hover: '#0B935F', pressed: '#097E51' }

  return {
    common: {
      primaryColor: brand.primary,
      primaryColorHover: brand.hover,
      primaryColorPressed: brand.pressed,
      primaryColorSuppl: brand.hover,
      infoColor: isDark ? '#4C9AFF' : '#2B7FF7',
      infoColorHover: isDark ? '#66AAFF' : '#1E6FE5',
      infoColorPressed: isDark ? '#3B88EB' : '#185EC7',
      infoColorSuppl: isDark ? '#66AAFF' : '#2B7FF7',
      borderRadius: '12px',
      fontFamily:
        "-apple-system, BlinkMacSystemFont, 'PingFang SC', 'Hiragino Sans GB', 'Microsoft YaHei', 'Helvetica Neue', Arial, sans-serif",
      bodyColor: isDark ? (isWarm ? '#141312' : '#121519') : isWarm ? '#F9F6F2' : '#F4F6F9',
      cardColor: isDark ? (isWarm ? '#1F1D1B' : '#1B2026') : '#FFFFFF',
      modalColor: isDark ? (isWarm ? '#1F1D1B' : '#1B2026') : '#FFFFFF',
      borderColor: isDark ? 'rgba(255,255,255,0.08)' : 'rgba(15, 23, 42, 0.06)',
    },
    Progress: {
      fillColor: brand.primary,
    },
    Layout: {
      siderColor: isDark ? (isWarm ? '#191716' : '#161A20') : '#FFFFFF',
      headerColor: isDark ? (isWarm ? '#191716' : '#161A20') : 'rgba(255, 255, 255, 0.88)',
      color: isDark ? (isWarm ? '#141312' : '#121519') : isWarm ? '#F9F6F2' : '#F4F6F9',
    },
    Card: {
      borderRadius: '16px',
      borderColor: isDark ? 'rgba(255,255,255,0.07)' : 'rgba(15, 23, 42, 0.05)',
    },
    Menu: {
      borderRadius: '10px',
      itemHeight: '42px',
    },
    Button: {
      borderRadiusMedium: '10px',
      borderRadiusSmall: '8px',
      borderRadiusTiny: '8px',
    },
    Input: {
      borderRadius: '10px',
    },
  }
})

function applyTheme(next) {
  const resolved = next === 'dark' ? 'dark' : 'light'
  theme.value = resolved
  const meta = document.querySelector('meta[name="color-scheme"]')
  if (meta) meta.content = resolved
  syncNativeStatusBar(resolved)
}

function handleToggleTheme() {
  const next = theme.value === 'dark' ? 'light' : 'dark'
  try {
    localStorage.setItem('anchoros-theme', next)
  } catch {}
  applyTheme(next)
}

function handleSetAccent(next) {
  const resolved = next === 'warm' ? 'warm' : 'blue'
  accent.value = resolved
  try {
    localStorage.setItem('anchoros-accent', resolved)
  } catch {}
}

onMounted(() => {
  syncHashRoute()
  window.addEventListener('hashchange', syncHashRoute)
  try {
    applyTheme(localStorage.getItem('anchoros-theme') || 'light')
    accent.value = localStorage.getItem('anchoros-accent') === 'warm' ? 'warm' : 'blue'
  } catch {
    applyTheme('light')
    accent.value = 'blue'
  }
  initNativeMobileBridge(theme.value)
})

onBeforeUnmount(() => {
  window.removeEventListener('hashchange', syncHashRoute)
})
</script>

<template>
  <NConfigProvider
    :theme="naiveTheme"
    :theme-overrides="themeOverrides"
    :locale="zhCN"
    :date-locale="dateZhCN"
  >
    <NMessageProvider>
      <AdminConsoleShell
        v-if="isAdminRoute"
        :theme="theme"
        @exit-admin="exitAdminRoute"
        @toggle-theme="handleToggleTheme"
      />
      <WorkspaceShell
        v-else
        :theme="theme"
        :accent="accent"
        @toggle-theme="handleToggleTheme"
        @set-accent="handleSetAccent"
      />
    </NMessageProvider>
  </NConfigProvider>
</template>
