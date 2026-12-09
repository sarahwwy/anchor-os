<script setup>
import { NButton, NSwitch } from 'naive-ui'

defineProps({
  theme: { type: String, required: true },
  accent: { type: String, required: true },
  summary: { type: Object, required: true },
  goal: { type: Object, required: true },
  latestNetWorthLabel: { type: String, default: '-' },
})

const emit = defineEmits([
  'toggle-theme',
  'set-accent',
  'open-notify-settings',
  'open-rules-modal',
  'open-butler-chat',
  'open-module',
  'open-goal-modal',
])

function downloadBackup() {
  window.open('/api/export/backup', '_blank')
}
</script>

<template>
  <div class="me-wrap">
    <!-- 个人头部卡片 -->
    <div class="me-profile-card">
      <div class="me-avatar">A</div>
      <div style="flex: 1; min-width: 0">
        <div class="me-name">AnchorOS 个人空间</div>
        <div class="me-sub">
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
