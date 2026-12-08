<script setup>
import { computed, onMounted, ref } from 'vue'
import { darkTheme, dateZhCN, NConfigProvider, NMessageProvider, zhCN } from 'naive-ui'
import WorkspaceShell from './components/WorkspaceShell.vue'

const theme = ref('light')
const accent = ref('blue')

const naiveTheme = computed(() => (theme.value === 'dark' ? darkTheme : null))

const themeOverrides = computed(() => {
  const isDark = theme.value === 'dark'
  const isWarm = accent.value === 'warm'

  const brand = isDark
    ? isWarm
      ? { primary: '#EA8546', hover: '#F2985E', pressed: '#D47337' }
      : { primary: '#4C84FF', hover: '#6495FF', pressed: '#3B72EB' }
    : isWarm
      ? { primary: '#C85A19', hover: '#B04C12', pressed: '#943F0E' }
      : { primary: '#245BDB', hover: '#1B4AC0', pressed: '#163D9E' }

  return {
    common: {
      primaryColor: brand.primary,
      primaryColorHover: brand.hover,
      primaryColorPressed: brand.pressed,
      primaryColorSuppl: brand.hover,
      infoColor: brand.primary,
      infoColorHover: brand.hover,
      infoColorPressed: brand.pressed,
      infoColorSuppl: brand.hover,
      borderRadius: '8px',
      fontFamily:
        "-apple-system, BlinkMacSystemFont, 'PingFang SC', 'Hiragino Sans GB', 'Microsoft YaHei', 'Helvetica Neue', Arial, sans-serif",
      bodyColor: isDark ? (isWarm ? '#151413' : '#141619') : '#FFFFFF',
      cardColor: isDark ? (isWarm ? '#211F1D' : '#1E2228') : '#FFFFFF',
      modalColor: isDark ? (isWarm ? '#211F1D' : '#1E2228') : '#FFFFFF',
      borderColor: isDark ? (isWarm ? '#312D29' : '#2C313A') : isWarm ? '#ECE7E0' : '#E8EAEE',
    },
    Progress: {
      fillColor: brand.primary,
    },
    Layout: {
      siderColor: isDark ? (isWarm ? '#1B1917' : '#181B20') : isWarm ? '#FAF8F6' : '#F7F8FA',
      headerColor: isDark ? (isWarm ? '#151413' : '#141619') : '#FFFFFF',
      color: isDark ? (isWarm ? '#151413' : '#141619') : '#FFFFFF',
    },
    Card: {
      borderRadius: '12px',
    },
    Menu: {
      borderRadius: '8px',
      itemHeight: '38px',
    },
  }
})

function applyTheme(next) {
  const resolved = next === 'dark' ? 'dark' : 'light'
  theme.value = resolved
  const meta = document.querySelector('meta[name="color-scheme"]')
  if (meta) meta.content = resolved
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
  try {
    applyTheme(localStorage.getItem('anchoros-theme') || 'light')
    accent.value = localStorage.getItem('anchoros-accent') === 'warm' ? 'warm' : 'blue'
  } catch {
    applyTheme('light')
    accent.value = 'blue'
  }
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
      <WorkspaceShell
        :theme="theme"
        :accent="accent"
        @toggle-theme="handleToggleTheme"
        @set-accent="handleSetAccent"
      />
    </NMessageProvider>
  </NConfigProvider>
</template>
