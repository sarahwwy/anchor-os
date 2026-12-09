<script setup>
import { computed, ref } from 'vue'
import { NButton, NCard, NInput, NModal, NTag } from 'naive-ui'

const props = defineProps({
  briefing: { type: Object, default: null },
  patrolling: { type: Boolean, default: false },
})

const emit = defineEmits([
  'patrol',
  'dismiss-alert',
  'navigate',
  'open-evening-draft',
  'save-evening-review',
  'open-notify-settings',
])

const collapsed = ref(false)
const showEveningModal = ref(false)
const eveningLoading = ref(false)
const eveningForm = ref({
  energyLevel: 4,
  progressNote: '',
  distractionNote: '',
  stats: null,
})

const energyOptions = [
  { level: 1, label: '1 · 疲惫' },
  { level: 2, label: '2 · 偏乱' },
  { level: 3, label: '3 · 平稳' },
  { level: 4, label: '4 · 专注' },
  { level: 5, label: '5 · 极佳' },
]

const alerts = computed(() => props.briefing?.alerts || [])
const tips = computed(() => props.briefing?.careTips || [])

function levelTag(lv) {
  return { URGENT: 'error', WARNING: 'warning', INFO: 'info' }[lv] || 'default'
}

function levelLabel(lv) {
  return { URGENT: '急需关注', WARNING: '提醒', INFO: '管家建议' }[lv] || lv
}

function openEveningWithDraft(draft) {
  eveningForm.value = {
    energyLevel: draft?.suggestedEnergy ?? 4,
    progressNote: draft?.draftProgressNote || '',
    distractionNote: draft?.draftDistractionNote || '',
    stats: draft || null,
  }
  showEveningModal.value = true
}

function triggerEveningDraft() {
  eveningLoading.value = true
  emit('open-evening-draft', (draft) => {
    eveningLoading.value = false
    if (draft) {
      openEveningWithDraft(draft)
    }
  })
}

function submitEveningReview() {
  emit('save-evening-review', {
    energyLevel: eveningForm.value.energyLevel,
    progressNote: eveningForm.value.progressNote,
    distractionNote: eveningForm.value.distractionNote,
  })
  showEveningModal.value = false
}
</script>

<template>
  <NCard
    v-if="briefing"
    :bordered="true"
    content-style="padding: 16px 18px;"
    aria-label="个人管家今日简报"
  >
    <div class="flex-between" style="gap: 10px; flex-wrap: wrap">
      <div class="flex-row" style="gap: 8px; flex-wrap: wrap">
        <NTag size="small" type="info" :bordered="false">个人管家 · 今日简报</NTag>
        <strong style="font-size: 14.5px">{{ briefing.greeting }}</strong>
        <span class="muted tnum" style="font-size: 12.5px">
          待服药 {{ briefing.pendingMedDosesToday }}/{{ briefing.totalMedDosesToday }} · 7日内提醒 {{ briefing.dueRemindersCount }} · 近3日精力 {{ briefing.recentAvgEnergy ?? '-' }}/5
        </span>
      </div>

      <div class="flex-row" style="gap: 6px; flex-shrink: 0">
        <NButton size="tiny" secondary type="primary" :loading="eveningLoading" @click="triggerEveningDraft">
          晚间一键收口
        </NButton>
        <NButton size="tiny" secondary @click="emit('open-notify-settings')">推送设置</NButton>
        <NButton size="tiny" :loading="patrolling" @click="emit('patrol')">重新巡检</NButton>
        <NButton size="tiny" quaternary @click="collapsed = !collapsed">
          {{ collapsed ? '展开' : '收起' }}
        </NButton>
      </div>
    </div>

    <div v-if="!collapsed" style="margin-top: 12px; display: flex; flex-direction: column; gap: 10px">
      <!-- 管家温和贴士 -->
      <div
        v-if="tips.length"
        class="panel-soft"
        style="padding: 10px 12px; border-left: 3px solid var(--brand); font-size: 13px; display: flex; flex-direction: column; gap: 4px"
      >
        <div v-for="(tip, idx) in tips" :key="idx" style="line-height: 1.5">
          {{ tip }}
        </div>
      </div>

      <!-- 规则巡检主动预警列表 -->
      <div v-if="alerts.length > 0" style="display: flex; flex-direction: column; gap: 6px">
        <div
          v-for="a in alerts.slice(0, 4)"
          :key="a.id"
          class="row-item flex-between"
          style="padding: 8px 10px; gap: 10px; flex-wrap: wrap"
        >
          <div style="flex: 1; min-width: 220px">
            <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
              <NTag size="tiny" :type="levelTag(a.level)" :bordered="false">{{ levelLabel(a.level) }}</NTag>
              <strong style="font-size: 13px">{{ a.title }}</strong>
            </div>
            <div v-if="a.detail" class="muted" style="font-size: 12px; margin-top: 2px">{{ a.detail }}</div>
          </div>

          <div class="flex-row" style="gap: 6px; flex-shrink: 0">
            <NButton
              v-if="a.actionDomain"
              size="tiny"
              type="primary"
              secondary
              @click="emit('navigate', a.actionDomain)"
            >
              去处理 →
            </NButton>
            <NButton size="tiny" quaternary @click="emit('dismiss-alert', a.id)">知道了</NButton>
          </div>
        </div>
      </div>
    </div>

    <!-- 晚间一键收口复盘弹窗 -->
    <NModal
      v-model:show="showEveningModal"
      preset="card"
      title="晚间一键收口 · 管家自动草拟今日复盘"
      style="width: min(600px, 95vw)"
    >
      <div style="display: flex; flex-direction: column; gap: 14px">
        <div v-if="eveningForm.stats" class="panel-soft flex-row tnum" style="padding: 10px 14px; gap: 16px; flex-wrap: wrap; font-size: 12.5px">
          <span>今日任务 <strong>{{ eveningForm.stats.completedTasksCount }}/{{ eveningForm.stats.totalTasksCount }}</strong></span>
          <span>今日服药 <strong>{{ eveningForm.stats.takenDosesCount }}/{{ eveningForm.stats.totalDosesCount }}</strong></span>
          <span>习惯打卡 <strong>{{ eveningForm.stats.habitsDoneCount }}/{{ eveningForm.stats.totalHabitsCount }}</strong></span>
          <span v-if="eveningForm.stats.todayWorkoutMinutes > 0">运动 <strong>{{ eveningForm.stats.todayWorkoutMinutes }} 分钟</strong></span>
        </div>

        <div>
          <label class="field-label">今日精力评分（管家建议 {{ eveningForm.energyLevel }} / 5）</label>
          <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
            <NButton
              v-for="opt in energyOptions"
              :key="opt.level"
              size="small"
              :type="eveningForm.energyLevel === opt.level ? 'primary' : 'default'"
              :secondary="eveningForm.energyLevel === opt.level"
              @click="eveningForm.energyLevel = opt.level"
            >
              {{ opt.label }}
            </NButton>
          </div>
        </div>

        <div>
          <label class="field-label">今日推进汇总（已自动生成，可自由微调）</label>
          <NInput v-model:value="eveningForm.progressNote" type="textarea" :rows="4" maxlength="1000" />
        </div>

        <div>
          <label class="field-label">岔路与觉察</label>
          <NInput v-model:value="eveningForm.distractionNote" type="textarea" :rows="3" maxlength="1000" />
        </div>

        <div class="modal-actions">
          <NButton @click="showEveningModal = false">取消</NButton>
          <NButton type="primary" @click="submitEveningReview">保存为今日复盘</NButton>
        </div>
      </div>
    </NModal>
  </NCard>
</template>
