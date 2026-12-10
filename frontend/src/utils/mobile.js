import { Capacitor } from '@capacitor/core'

export const API_BASE_KEY = 'anchoros-api-base-url'

export function isNativeApp() {
  try {
    return Capacitor.isNativePlatform()
  } catch {
    return false
  }
}

export function isIosApp() {
  try {
    return Capacitor.getPlatform() === 'ios'
  } catch {
    return false
  }
}

export function normalizeBaseUrl(raw) {
  if (!raw) return ''
  let s = String(raw).trim()
  if (!s) return ''
  if (!/^https?:\/\//i.test(s)) {
    s = `http://${s}`
  }
  return s.replace(/\/+$/, '')
}

export function getApiBaseUrl() {
  try {
    const saved = localStorage.getItem(API_BASE_KEY)
    if (saved && saved.trim()) return normalizeBaseUrl(saved)
  } catch {}
  const envBase = import.meta.env?.VITE_API_BASE_URL
  return envBase ? normalizeBaseUrl(envBase) : ''
}

export function setApiBaseUrl(url) {
  const normalized = normalizeBaseUrl(url)
  try {
    if (normalized) localStorage.setItem(API_BASE_KEY, normalized)
    else localStorage.removeItem(API_BASE_KEY)
  } catch {}
  return normalized
}

export function resolveApiUrl(path) {
  if (!path) return path
  if (/^https?:\/\//i.test(path)) return path
  const base = getApiBaseUrl()
  if (!base) return path
  return `${base}${path.startsWith('/') ? '' : '/'}${path}`
}

export async function testServerConnection(rawUrl) {
  const base = normalizeBaseUrl(rawUrl)
  const target = base ? `${base}/api/auth/mode` : '/api/auth/mode'
  const start = performance.now()
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), 6000)
  try {
    const res = await fetch(target, { signal: controller.signal })
    const latencyMs = Math.round(performance.now() - start)
    const json = await res.json()
    if (!res.ok || json?.code !== 0) {
      throw new Error(json?.message || `HTTP ${res.status}`)
    }
    return {
      ok: true,
      latencyMs,
      baseUrl: base,
      authRequired: !!json?.data?.authRequired,
    }
  } catch (err) {
    return {
      ok: false,
      error: err?.name === 'AbortError' ? '连接超时（6秒），请检查服务器 IP、端口与同一 Wi-Fi 网络' : (err?.message || '连接失败'),
    }
  } finally {
    clearTimeout(timer)
  }
}

export async function hapticTap(style = 'light') {
  if (!isNativeApp()) return
  try {
    const { Haptics, ImpactStyle } = await import('@capacitor/haptics')
    const map = {
      light: ImpactStyle.Light,
      medium: ImpactStyle.Medium,
      heavy: ImpactStyle.Heavy,
    }
    await Haptics.impact({ style: map[style] || ImpactStyle.Light })
  } catch {}
}

export async function hapticSuccess() {
  if (!isNativeApp()) return
  try {
    const { Haptics, NotificationType } = await import('@capacitor/haptics')
    await Haptics.notification({ type: NotificationType.Success })
  } catch {}
}

export async function syncNativeStatusBar(theme = 'light') {
  if (!isNativeApp()) return
  try {
    const { StatusBar, Style } = await import('@capacitor/status-bar')
    await StatusBar.setStyle({
      style: theme === 'dark' ? Style.Dark : Style.Light,
    })
  } catch {}
}

export async function initNativeMobileBridge(theme = 'light') {
  if (!isNativeApp()) return
  document.documentElement.classList.add('is-native-app')
  if (isIosApp()) {
    document.documentElement.classList.add('is-ios-app')
  }

  await syncNativeStatusBar(theme)

  try {
    const { Keyboard, KeyboardResize } = await import('@capacitor/keyboard')
    await Keyboard.setResizeMode({ mode: KeyboardResize.Body }).catch(() => {})
    await Keyboard.setScroll({ isDisabled: false }).catch(() => {})
  } catch {}

  try {
    const { App } = await import('@capacitor/app')
    App.addListener('appStateChange', ({ isActive }) => {
      if (isActive) {
        window.dispatchEvent(new CustomEvent('anchoros:app-resume'))
      }
    })
  } catch {}
}
