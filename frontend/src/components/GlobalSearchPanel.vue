<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { NButton, NEmpty, NInput, NSpin, NTag, useMessage } from 'naive-ui'
import { searchApi } from '../api/search'

const props = defineProps({
  active: { type: Boolean, default: false },
})
const emit = defineEmits(['navigate'])

const message = useMessage()
const HISTORY_KEY = 'anchoros.search.history'

const query = ref('')
const loading = ref(false)
const result = ref(null)
const modules = ref([])
const selectedModules = ref([])
const expanded = ref({})
const history = ref([])
const inputRef = ref(null)
let timer = null
let seq = 0

onMounted(async () => {
  try {
    history.value = JSON.parse(localStorage.getItem(HISTORY_KEY) || '[]')
  } catch {
    history.value = []
  }
  try {
    modules.value = await searchApi.modules()
  } catch {
    modules.value = []
  }
})

watch(
  () => props.active,
  (val) => {
    if (val) nextTick(() => inputRef.value?.focus())
  },
  { immediate: true }
)

const keywords = computed(() => query.value.trim().split(/\s+/).filter(Boolean))

function onInput() {
  clearTimeout(timer)
  expanded.value = {}
  if (!query.value.trim()) {
    result.value = null
    return
  }
  timer = setTimeout(() => runSearch(), 250)
}

function toggleModule(key) {
  const idx = selectedModules.value.indexOf(key)
  if (idx >= 0) selectedModules.value.splice(idx, 1)
  else selectedModules.value.push(key)
  expanded.value = {}
  if (query.value.trim()) runSearch()
}

async function runSearch(limit = 5, onlyModule = null) {
  const q = query.value.trim()
  if (!q) return
  const mySeq = ++seq
  loading.value = true
  try {
    const mods = onlyModule ? [onlyModule] : selectedModules.value
    const data = await searchApi.search(q, { modules: mods, limit })
    if (mySeq !== seq) return
    if (onlyModule && result.value) {
      const idx = result.value.groups.findIndex((g) => g.module === onlyModule)
      const fresh = data.groups.find((g) => g.module === onlyModule)
      if (idx >= 0 && fresh) result.value.groups[idx] = fresh
    } else {
      result.value = data
    }
  } catch (err) {
    if (mySeq === seq) message.error(err.message)
  } finally {
    if (mySeq === seq) loading.value = false
  }
}

async function showMore(group) {
  expanded.value[group.module] = true
  await runSearch(50, group.module)
}

function saveHistory(q) {
  const list = [q, ...history.value.filter((h) => h !== q)].slice(0, 10)
  history.value = list
  localStorage.setItem(HISTORY_KEY, JSON.stringify(list))
}

function clearHistory() {
  history.value = []
  localStorage.removeItem(HISTORY_KEY)
}

function useHistory(h) {
  query.value = h
  runSearch()
}

function open(item) {
  saveHistory(query.value.trim())
  emit('navigate', item.link)
}

function escapeHtml(s) {
  return s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
}

function highlight(text) {
  let html = escapeHtml(text || '')
  for (const kw of keywords.value) {
    const safe = escapeHtml(kw).replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
    html = html.replace(new RegExp(`(${safe})`, 'gi'), '<mark class="search-hit">$1</mark>')
  }
  return html
}
</script>

<template>
  <div class="search-panel" style="display: flex; flex-direction: column; gap: 10px; padding-top: 8px">
    <NInput
      ref="inputRef"
      v-model:value="query"
      clearable
      maxlength="120"
      placeholder="搜索想法、就诊、提醒、人脉、复盘…（空格分隔多个关键词）"
      @update:value="onInput"
      @keyup.enter="runSearch()"
    />

    <div v-if="modules.length" class="flex-row" style="gap: 6px; flex-wrap: wrap">
      <NTag
        v-for="m in modules"
        :key="m.key"
        size="small"
        checkable
        :checked="selectedModules.includes(m.key)"
        @update:checked="toggleModule(m.key)"
      >
        {{ m.label }}
      </NTag>
    </div>

    <div v-if="!query.trim() && history.length" class="muted" style="font-size: 12px">
      <div class="flex-between" style="margin-bottom: 4px">
        <span>最近搜索</span>
        <NButton text size="tiny" @click="clearHistory">清空</NButton>
      </div>
      <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
        <NTag v-for="h in history" :key="h" size="small" round style="cursor: pointer" @click="useHistory(h)">
          {{ h }}
        </NTag>
      </div>
    </div>

    <NSpin :show="loading">
      <div style="min-height: 60px; max-height: 52vh; overflow-y: auto">
        <NEmpty v-if="query.trim() && result && result.total === 0 && !loading" description="没有找到相关内容" />
        <template v-if="result && result.total > 0">
          <div class="muted" style="font-size: 12px; margin-bottom: 6px">共 {{ result.total }} 条结果</div>
          <div v-for="g in result.groups" :key="g.module" style="margin-bottom: 12px">
            <div class="flex-between" style="margin-bottom: 4px">
              <strong style="font-size: 13px">{{ g.label }}（{{ g.count }}）</strong>
              <NButton
                v-if="g.count > g.items.length && !expanded[g.module]"
                text
                size="tiny"
                type="primary"
                @click="showMore(g)"
              >
                查看更多
              </NButton>
            </div>
            <button
              v-for="it in g.items"
              :key="g.module + it.id"
              type="button"
              class="panel-soft"
              style="display: block; width: 100%; text-align: left; padding: 8px 10px; margin-bottom: 6px"
              @click="open(it)"
            >
              <div class="flex-between">
                <span style="font-weight: 500; font-size: 13.5px" v-html="highlight(it.title)"></span>
                <span class="muted" style="font-size: 11.5px">{{ it.date || '' }}</span>
              </div>
              <div class="muted" style="font-size: 12px" v-html="highlight(it.snippet)"></div>
            </button>
          </div>
        </template>
      </div>
    </NSpin>
  </div>
</template>

<style scoped>
:deep(.search-hit) {
  background: rgba(250, 190, 40, 0.35);
  color: inherit;
  border-radius: 2px;
  padding: 0 1px;
}
</style>
