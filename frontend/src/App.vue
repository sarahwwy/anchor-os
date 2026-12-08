<script setup>
import { onMounted, ref } from 'vue'
import { api } from './api/client'
import MainlinePanel from './components/MainlinePanel.vue'
import InboxPanel from './components/InboxPanel.vue'
import ReviewPanel from './components/ReviewPanel.vue'
import BlueprintPanel from './components/BlueprintPanel.vue'

const activeTab = ref('hub')
const loading = ref(true)

const summary = ref({
  mainlineDays: 1,
  todayTotalTasks: 0,
  todayDoneTasks: 0,
  parkedThoughts: 0,
  totalReviews: 0,
})

const goal = ref({
  title: '',
  description: '',
  startDate: '',
})
const tasks = ref([])
const thoughts = ref([])
const thoughtFilter = ref('PARKED')
const todayReview = ref(null)
const recentReviews = ref([])

// Mainline edit modal state
const editingGoal = ref(false)
const goalForm = ref({ title: '', description: '', startDate: '' })

// Toast feedback
const toast = ref({ show: false, message: '', isError: false })
let toastTimer = null

function notify(message, isError = false) {
  toast.value = { show: true, message, isError }
  if (toastTimer) clearTimeout(toastTimer)
  toastTimer = setTimeout(() => {
    toast.value.show = false
  }, 2600)
}

async function refreshSummary() {
  summary.value = await api.getSummary()
}

async function loadThoughts() {
  const status = thoughtFilter.value === 'ALL' ? undefined : thoughtFilter.value
  thoughts.value = await api.listThoughts({ status })
}

async function loadAll() {
  loading.value = true
  try {
    const [goalData, taskData, summaryData, todayRev, recentRev] = await Promise.all([
      api.getMainlineGoal(),
      api.listFocusTasks(),
      api.getSummary(),
      api.getReviewByDate(),
      api.listReviews(),
    ])
    goal.value = goalData
    tasks.value = taskData
    summary.value = summaryData
    todayReview.value = todayRev
    recentReviews.value = recentRev
    await loadThoughts()
  } catch (err) {
    notify(err.message || '连接后端服务失败，请确认 Spring Boot 已启动', true)
  } finally {
    loading.value = false
  }
}

function openGoalModal() {
  goalForm.value = {
    title: goal.value.title || '',
    description: goal.value.description || '',
    startDate: goal.value.startDate || '',
  }
  editingGoal.value = true
}

async function saveGoal() {
  if (!goalForm.value.title.trim()) return
  try {
    goal.value = await api.updateMainlineGoal(goalForm.value)
    editingGoal.value = false
    await refreshSummary()
    notify('核心主线已更新')
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleCreateTask(payload) {
  try {
    await api.createFocusTask(payload)
    tasks.value = await api.listFocusTasks()
    await refreshSummary()
    notify('已加入今日聚焦')
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleToggleTask(id) {
  try {
    await api.toggleFocusTask(id)
    tasks.value = await api.listFocusTasks()
    await refreshSummary()
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleDeleteTask(id) {
  try {
    await api.deleteFocusTask(id)
    tasks.value = await api.listFocusTasks()
    await refreshSummary()
    notify('已移除该任务')
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleCreateThought(payload) {
  try {
    await api.createThought(payload)
    await Promise.all([loadThoughts(), refreshSummary()])
    notify('已停进想法停车场，安心回到主线')
  } catch (err) {
    notify(err.message, true)
  }
}

async function handlePromoteThought(id) {
  try {
    await api.promoteThought(id)
    await Promise.all([
      loadThoughts(),
      api.listFocusTasks().then((d) => (tasks.value = d)),
      refreshSummary(),
    ])
    notify('已一键提拔为今日主线聚焦任务')
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleUpdateThoughtStatus({ id, status }) {
  try {
    await api.updateThoughtStatus(id, status)
    await Promise.all([loadThoughts(), refreshSummary()])
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleDeleteThought(id) {
  try {
    await api.deleteThought(id)
    await Promise.all([loadThoughts(), refreshSummary()])
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleFilterChange(status) {
  thoughtFilter.value = status
  try {
    await loadThoughts()
  } catch (err) {
    notify(err.message, true)
  }
}

async function handleSaveReview(payload) {
  try {
    todayReview.value = await api.saveReview(payload)
    recentReviews.value = await api.listReviews()
    await refreshSummary()
    notify('今日复盘已保存')
  } catch (err) {
    notify(err.message, true)
  }
}

onMounted(loadAll)
</script>

<template>
  <div class="app-shell">
    <header class="topbar">
      <div class="topbar-inner">
        <div class="brand">
          <div class="brand-mark">A</div>
          <div class="brand-text">
            <span class="brand-name">AnchorOS</span>
            <span class="brand-sub">锚点 · 个人中枢 V1</span>
          </div>
        </div>

        <nav class="nav-tabs" aria-label="主导航">
          <button
            id="tab-hub"
            type="button"
            class="nav-tab"
            :class="{ active: activeTab === 'hub' }"
            @click="activeTab = 'hub'"
          >
            今日中枢
          </button>
          <button
            id="tab-review"
            type="button"
            class="nav-tab"
            :class="{ active: activeTab === 'review' }"
            @click="activeTab = 'review'"
          >
            每日复盘
          </button>
          <button
            id="tab-blueprint"
            type="button"
            class="nav-tab"
            :class="{ active: activeTab === 'blueprint' }"
            @click="activeTab = 'blueprint'"
          >
            平台蓝图
          </button>
        </nav>

        <div class="summary-strip">
          <span class="summary-metric">
            主线第 <strong>{{ summary.mainlineDays }}</strong> 天
          </span>
          <span class="summary-metric">
            今日完成 <strong>{{ summary.todayDoneTasks }}/{{ summary.todayTotalTasks }}</strong>
          </span>
          <span class="summary-metric">
            停车场 <strong>{{ summary.parkedThoughts }}</strong>
          </span>
        </div>
      </div>
    </header>

    <main class="main-container">
      <!-- 顶部唯一主线锚点 -->
      <section v-if="activeTab === 'hub'" class="surface-card anchor-banner" aria-label="当前核心主线">
        <div>
          <div class="anchor-meta">
            <span class="anchor-label">唯一核心主线</span>
            <span class="anchor-days">已锚定第 {{ summary.mainlineDays }} 天</span>
          </div>
          <h1 class="anchor-title">{{ goal.title || '正在加载主线...' }}</h1>
          <p v-if="goal.description" class="anchor-desc">{{ goal.description }}</p>
        </div>
        <button id="edit-goal-btn" type="button" class="btn btn-ghost" @click="openGoalModal">
          调整主线
        </button>
      </section>

      <!-- 视图 1：今日中枢（主线聚焦 + 思维倾倒箱双栏） -->
      <div v-if="activeTab === 'hub'" class="workspace-grid">
        <MainlinePanel
          :tasks="tasks"
          :loading="loading"
          @create-task="handleCreateTask"
          @toggle-task="handleToggleTask"
          @delete-task="handleDeleteTask"
        />

        <InboxPanel
          :thoughts="thoughts"
          :active-status="thoughtFilter"
          @create-thought="handleCreateThought"
          @promote-thought="handlePromoteThought"
          @update-status="handleUpdateThoughtStatus"
          @delete-thought="handleDeleteThought"
          @change-filter="handleFilterChange"
        />
      </div>

      <!-- 视图 2：每日极简复盘 -->
      <ReviewPanel
        v-else-if="activeTab === 'review'"
        :today-review="todayReview"
        :recent-reviews="recentReviews"
        @save-review="handleSaveReview"
      />

      <!-- 视图 3：平台全景蓝图 -->
      <BlueprintPanel v-else />
    </main>

    <!-- 调整核心主线弹窗 -->
    <div v-if="editingGoal" class="modal-backdrop" @click.self="editingGoal = false">
      <div class="modal-card" role="dialog" aria-modal="true" aria-label="调整核心主线">
        <h2>调整当前阶段唯一主线</h2>
        <div class="modal-field">
          <label for="goal-title-input" class="field-label">主线标题</label>
          <input
            id="goal-title-input"
            v-model="goalForm.title"
            type="text"
            class="input-field"
            placeholder="例如：拿下下一份 Java 后端开发工作"
            maxlength="120"
          />
        </div>
        <div class="modal-field">
          <label for="goal-desc-input" class="field-label">边界与约定（可选）</label>
          <textarea
            id="goal-desc-input"
            v-model="goalForm.description"
            class="textarea-field"
            placeholder="写一句提醒自己的边界，例如：未来 2 周冻结副业与转行焦虑，专注推进简历与面试。"
            maxlength="500"
          ></textarea>
        </div>
        <div class="modal-field">
          <label for="goal-date-input" class="field-label">开始日期</label>
          <input id="goal-date-input" v-model="goalForm.startDate" type="date" class="input-field" />
        </div>
        <div class="modal-actions">
          <button type="button" class="btn btn-ghost" @click="editingGoal = false">取消</button>
          <button id="save-goal-btn" type="button" class="btn btn-primary" @click="saveGoal">保存主线</button>
        </div>
      </div>
    </div>

    <div v-if="toast.show" class="toast" :class="{ error: toast.isError }">
      {{ toast.message }}
    </div>
  </div>
</template>
