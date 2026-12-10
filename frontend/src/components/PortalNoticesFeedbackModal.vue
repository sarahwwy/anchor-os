<script setup>
import { ref, watch } from 'vue'
import { NButton, NEmpty, NInput, NModal, NTab, NTabs, NTag, useMessage } from 'naive-ui'
import { portalApi } from '../api/admin'

const props = defineProps({
  show: { type: Boolean, default: false },
  initialTab: { type: String, default: 'announcements' },
})

const emit = defineEmits(['update:show'])
const message = useMessage()

const activeTab = ref(props.initialTab || 'announcements')
const announcements = ref([])
const myFeedbacks = ref([])
const feedbackDraft = ref('')
const submitting = ref(false)
const loading = ref(false)

async function loadData() {
  loading.value = true
  try {
    const [anns, fbs] = await Promise.all([portalApi.listAnnouncements(), portalApi.listMyFeedbacks()])
    announcements.value = anns || []
    myFeedbacks.value = fbs || []
  } catch (err) {
    message.error(err.message)
  } finally {
    loading.value = false
  }
}

watch(
  () => [props.show, props.initialTab],
  ([visible, tab]) => {
    if (visible) {
      if (tab) activeTab.value = tab
      loadData()
    }
  }
)

async function submitFeedback() {
  const content = feedbackDraft.value.trim()
  if (!content) {
    message.warning('请输入反馈内容')
    return
  }
  submitting.value = true
  try {
    await portalApi.submitFeedback({ content })
    feedbackDraft.value = ''
    message.success('感谢反馈！已提交至 Web 管理端，管理员回复后会展示在此处')
    await loadData()
  } catch (err) {
    message.error(err.message)
  } finally {
    submitting.value = false
  }
}

function fmtTime(iso) {
  if (!iso) return ''
  return String(iso).replace('T', ' ').slice(0, 16)
}
</script>

<template>
  <NModal
    :show="show"
    preset="card"
    title="系统公告与意见反馈"
    style="width: min(600px, 94vw)"
    @update:show="(v) => emit('update:show', v)"
  >
    <NTabs v-model:value="activeTab" type="segment" size="small" style="margin-bottom: 14px">
      <NTab name="announcements">📢 系统公告 ({{ announcements.length }})</NTab>
      <NTab name="feedbacks">💬 意见反馈 ({{ myFeedbacks.length }})</NTab>
    </NTabs>

    <div v-if="activeTab === 'announcements'" style="display: flex; flex-direction: column; gap: 10px; max-height: 440px; overflow-y: auto">
      <NEmpty v-if="!loading && announcements.length === 0" description="暂无系统公告" />
      <div
        v-for="a in announcements"
        :key="a.id"
        class="panel-soft"
        style="padding: 14px 16px; display: flex; flex-direction: column; gap: 6px"
      >
        <div class="flex-between" style="gap: 8px; flex-wrap: wrap">
          <div class="flex-row" style="gap: 6px; align-items: center">
            <NTag v-if="a.pinned" size="tiny" type="warning" :bordered="false">置顶</NTag>
            <NTag
              size="tiny"
              :type="a.level === 'IMPORTANT' ? 'error' : a.level === 'MAINTENANCE' ? 'warning' : 'info'"
              :bordered="false"
            >
              {{ a.level === 'IMPORTANT' ? '重要' : a.level === 'MAINTENANCE' ? '维护' : '通知' }}
            </NTag>
            <strong style="font-size: 14.5px">{{ a.title }}</strong>
          </div>
          <span class="muted tnum" style="font-size: 11.5px">{{ fmtTime(a.publishedAt || a.createdAt) }}</span>
        </div>
        <div class="secondary" style="font-size: 13px; line-height: 1.6; white-space: pre-wrap">{{ a.content }}</div>
      </div>
    </div>

    <div v-else style="display: flex; flex-direction: column; gap: 14px">
      <div class="panel-soft" style="padding: 12px 14px; display: flex; flex-direction: column; gap: 8px">
        <NInput
          v-model:value="feedbackDraft"
          type="textarea"
          :rows="3"
          placeholder="写下你的使用体验、问题反馈或新功能建议..."
        />
        <div style="display: flex; justify-content: flex-end">
          <NButton size="small" type="primary" :loading="submitting" @click="submitFeedback">提交反馈</NButton>
        </div>
      </div>

      <div style="display: flex; flex-direction: column; gap: 8px; max-height: 300px; overflow-y: auto">
        <NEmpty v-if="!loading && myFeedbacks.length === 0" description="你还没有提交过意见反馈" />
        <div
          v-for="fb in myFeedbacks"
          :key="fb.id"
          class="row-item"
          style="padding: 12px 14px; display: flex; flex-direction: column; gap: 6px"
        >
          <div class="flex-between">
            <span class="muted tnum" style="font-size: 11.5px">{{ fmtTime(fb.createdAt) }}</span>
            <NTag size="tiny" :type="fb.status === 'RESOLVED' ? 'success' : 'warning'" :bordered="false">
              {{ fb.status === 'RESOLVED' ? '已回复' : '待处理' }}
            </NTag>
          </div>
          <div style="font-size: 13.5px; white-space: pre-wrap">{{ fb.content }}</div>
          <div
            v-if="fb.replyContent"
            style="font-size: 12.5px; padding: 8px 10px; border-radius: 8px; background: rgba(14, 169, 110, 0.08); color: var(--ink-1)"
          >
            <strong>管理员回复：</strong>{{ fb.replyContent }}
            <span class="muted tnum" style="font-size: 11px; margin-left: 6px">{{ fmtTime(fb.repliedAt) }}</span>
          </div>
        </div>
      </div>
    </div>
  </NModal>
</template>
