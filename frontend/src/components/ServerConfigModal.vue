<script setup>
import { ref, watch } from 'vue'
import { NButton, NInput, NModal, NTag, useMessage } from 'naive-ui'
import { getApiBaseUrl, isNativeApp, setApiBaseUrl, testServerConnection } from '../utils/mobile'

const props = defineProps({
  show: { type: Boolean, default: false },
})

const emit = defineEmits(['update:show', 'saved'])
const message = useMessage()

const serverUrl = ref('')
const testing = ref(false)
const testResult = ref(null)
const nativeEnv = isNativeApp()

watch(
  () => props.show,
  (visible) => {
    if (visible) {
      serverUrl.value = getApiBaseUrl()
      testResult.value = null
    }
  }
)

async function handleTest() {
  testing.value = true
  testResult.value = null
  try {
    testResult.value = await testServerConnection(serverUrl.value)
    if (testResult.value.ok) {
      message.success(`连接成功（延迟 ${testResult.value.latencyMs}ms）`)
    } else {
      message.error(testResult.value.error)
    }
  } finally {
    testing.value = false
  }
}

function handleSave() {
  const saved = setApiBaseUrl(serverUrl.value)
  message.success(saved ? `已切换后端服务器：${saved}` : '已恢复默认同源地址')
  emit('saved', saved)
  emit('update:show', false)
}

function handleReset() {
  serverUrl.value = ''
  setApiBaseUrl('')
  testResult.value = null
  message.info('已清空自定义服务器地址')
  emit('saved', '')
  emit('update:show', false)
}
</script>

<template>
  <NModal
    :show="show"
    preset="card"
    title="后端服务器地址配置"
    style="width: min(460px, 94vw)"
    @update:show="(v) => emit('update:show', v)"
  >
    <div style="display: flex; flex-direction: column; gap: 14px">
      <div class="flex-row" style="gap: 8px; align-items: center">
        <NTag size="small" :type="nativeEnv ? 'info' : 'success'" :bordered="false">
          {{ nativeEnv ? '📱 原生 App 运行环境' : '🌐 浏览器运行环境' }}
        </NTag>
        <span class="muted" style="font-size: 12px">数据完全保存在你自己的后端服务中</span>
      </div>

      <div>
        <label class="field-label">AnchorOS 后端地址（支持局域网 IP 或 HTTPS 域名）</label>
        <NInput
          v-model:value="serverUrl"
          placeholder="例如：http://192.168.1.100:8080 或 https://anchor.example.com"
          clearable
          @keyup.enter="handleTest"
        />
        <div class="muted" style="font-size: 12px; margin-top: 6px; line-height: 1.5">
          • 手机与电脑在同一 Wi-Fi 时，填写电脑局域网 IP + <code>:8080</code> 即可同步。<br />
          • 若已部署到云服务器或内网穿透（Tailscale / Cloudflare Tunnel），填写对应域名即可随时随地访问。
        </div>
      </div>

      <div
        v-if="testResult"
        class="panel-soft"
        style="padding: 10px 12px; font-size: 12.5px"
        :style="{ borderColor: testResult.ok ? 'var(--ok-ink)' : 'var(--danger-ink)' }"
      >
        <div v-if="testResult.ok" style="color: var(--ok-ink); font-weight: 600">
          ✓ 服务器连接正常 · 延迟 {{ testResult.latencyMs }}ms
          <span class="muted" style="font-weight: 400">
            （{{ testResult.authRequired ? '多用户强认证模式' : '个人/多用户兼容模式' }}）
          </span>
        </div>
        <div v-else style="color: var(--danger-ink)">
          ✕ 连接失败：{{ testResult.error }}
        </div>
      </div>

      <div class="flex-between" style="gap: 8px; margin-top: 4px">
        <NButton size="small" quaternary @click="handleReset">恢复默认</NButton>
        <div class="flex-row" style="gap: 8px">
          <NButton size="small" :loading="testing" @click="handleTest">测试连接</NButton>
          <NButton size="small" type="primary" @click="handleSave">保存并重新加载</NButton>
        </div>
      </div>
    </div>
  </NModal>
</template>
