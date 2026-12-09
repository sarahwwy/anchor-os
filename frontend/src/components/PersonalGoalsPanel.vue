<script setup>
import { onMounted, reactive, ref } from 'vue'
import { NButton, NCard, NEmpty, NInput, NModal, NPopconfirm, NProgress, NSelect, NTab, NTabs, NTag, useMessage } from 'naive-ui'
import { stageBApi } from '../api/stageB'

const message = useMessage()
const statusFilter = ref('ALL')
const goals = ref([])
const taskDrafts = reactive({})

const showModal = ref(false)
const editingId = ref(null)
const form = ref({
  title: '',
  description: '',
  category: '个人成长',
  status: 'ACTIVE',
  deadline: '',
})

const catOptions = ['个人成长', '健康体能', '财务储蓄', '考证学习', '生活兴趣'].map((v) => ({ label: v, value: v }))
const statusOptions = [
  { label: '进行中', value: 'ACTIVE' },
  { label: '已完成', value: 'COMPLETED' },
  { label: '已放弃', value: 'ABANDONED' },
]
const taskStatusMap = {
  TODO: { label: '待开始', type: 'default', next: 'DOING' },
  DOING: { label: '进行中', type: 'info', next: 'DONE' },
  DONE: { label: '已完成', type: 'success', next: 'TODO' },
}

async function load() {
  try {
    goals.value = await stageBApi.listGoals(statusFilter.value)
  } catch (err) {
    message.error(err.message)
  }
}

function openCreate() {
  editingId.value = null
  form.value = { title: '', description: '', category: '个人成长', status: 'ACTIVE', deadline: '' }
  showModal.value = true
}

function openEdit(g) {
  editingId.value = g.id
  form.value = {
    title: g.title,
    description: g.description || '',
    category: g.category || '个人成长',
    status: g.status || 'ACTIVE',
    deadline: g.deadline || '',
  }
  showModal.value = true
}

async function saveGoal() {
  if (!form.value.title.trim()) return
  const payload = { ...form.value, deadline: form.value.deadline || null }
  try {
    if (editingId.value) {
      await stageBApi.updateGoal(editingId.value, payload)
      message.success('目标已更新')
    } else {
      await stageBApi.createGoal(payload)
      message.success('已创建并行目标')
    }
    showModal.value = false
    await load()
  } catch (err) {
    message.error(err.message)
  }
}

async function deleteGoal(id) {
  try {
    await stageBApi.deleteGoal(id)
    message.success('已删除目标')
    await load()
  } catch (err) {
    message.error(err.message)
  }
}

async function addTask(goalId) {
  const t = (taskDrafts[goalId] || '').trim()
  if (!t) return
  try {
    await stageBApi.addGoalTask(goalId, { title: t, status: 'TODO' })
    taskDrafts[goalId] = ''
    await load()
  } catch (err) {
    message.error(err.message)
  }
}

async function cycleTask(task) {
  const next = taskStatusMap[task.status]?.next || 'DONE'
  try {
    await stageBApi.updateGoalTaskStatus(task.id, next)
    await load()
  } catch (err) {
    message.error(err.message)
  }
}

async function deleteTask(taskId) {
  try {
    await stageBApi.deleteGoalTask(taskId)
    await load()
  } catch (err) {
    message.error(err.message)
  }
}

function goalStatusLabel(s) {
  return { ACTIVE: '进行中', COMPLETED: '已完成', ABANDONED: '已放弃' }[s] || s
}
function goalStatusType(s) {
  return { ACTIVE: 'info', COMPLETED: 'success', ABANDONED: 'default' }[s] || 'default'
}

onMounted(load)
</script>

<template>
  <div style="display: flex; flex-direction: column; gap: 14px">
    <div class="flex-between" style="flex-wrap: wrap; gap: 10px">
      <NTabs v-model:value="statusFilter" type="segment" size="small" style="width: 340px; max-width: 100%" @update:value="load">
        <NTab name="ALL">全部</NTab>
        <NTab name="ACTIVE">进行中</NTab>
        <NTab name="COMPLETED">已完成</NTab>
        <NTab name="ABANDONED">已放弃</NTab>
      </NTabs>
      <NButton type="primary" size="small" @click="openCreate">+ 新建并行目标</NButton>
    </div>

    <NCard v-if="goals.length === 0">
      <NEmpty description="暂无并行目标，点击右上角添加一个（如：减重目标、考证计划、储蓄目标）" />
    </NCard>

    <div v-else class="grid-2" style="gap: 14px">
      <NCard v-for="g in goals" :key="g.id" :bordered="true" content-style="padding: 18px 20px; display: flex; flex-direction: column; gap: 12px;">
        <div class="flex-between-start" style="gap: 8px">
          <div>
            <div class="flex-row" style="gap: 6px; flex-wrap: wrap; margin-bottom: 4px">
              <strong style="font-size: 15.5px">{{ g.title }}</strong>
              <NTag size="tiny" :type="goalStatusType(g.status)" :bordered="false">{{ goalStatusLabel(g.status) }}</NTag>
              <NTag v-if="g.category" size="tiny" :bordered="false">{{ g.category }}</NTag>
            </div>
            <div v-if="g.description" class="muted" style="font-size: 12.5px">{{ g.description }}</div>
            <div v-if="g.deadline" class="muted tnum" style="font-size: 12px; margin-top: 2px">截止：{{ g.deadline }}</div>
          </div>
          <div class="flex-row" style="gap: 4px; flex-shrink: 0">
            <NButton size="tiny" quaternary @click="openEdit(g)">编辑</NButton>
            <NPopconfirm @positive-click="deleteGoal(g.id)">
              <template #trigger>
                <NButton size="tiny" quaternary type="error">删除</NButton>
              </template>
              确认删除该目标及其子任务？
            </NPopconfirm>
          </div>
        </div>

        <div class="flex-row" style="gap: 10px">
          <NProgress type="line" :percentage="g.progressPercent || 0" :show-indicator="false" :height="7" style="flex: 1" />
          <strong class="tnum" style="font-size: 13px; color: var(--brand)">{{ g.progressPercent || 0 }}%</strong>
        </div>

        <!-- 子任务列表（独立状态切换） -->
        <div v-if="g.tasks && g.tasks.length" style="display: flex; flex-direction: column; gap: 6px">
          <div v-for="t in g.tasks" :key="t.id" class="subtask-row">
            <div class="flex-row" style="gap: 8px; min-width: 0; flex: 1">
              <NTag
                size="tiny"
                :type="taskStatusMap[t.status]?.type || 'default'"
                style="cursor: pointer; flex-shrink: 0"
                @click="cycleTask(t)"
              >
                {{ taskStatusMap[t.status]?.label || t.status }}
              </NTag>
              <span :style="{ fontSize: '13px', textDecoration: t.status === 'DONE' ? 'line-through' : 'none', opacity: t.status === 'DONE' ? 0.6 : 1 }">
                {{ t.title }}
              </span>
            </div>
            <NButton text size="tiny" type="error" @click="deleteTask(t.id)">×</NButton>
          </div>
        </div>

        <div style="display: flex; gap: 8px; padding-top: 8px; border-top: 1px solid var(--line)">
          <NInput
            v-model:value="taskDrafts[g.id]"
            size="small"
            placeholder="+ 添加子任务（点击状态标签可循环切换）"
            @keyup.enter="addTask(g.id)"
          />
          <NButton size="small" secondary type="primary" @click="addTask(g.id)">添加</NButton>
        </div>
      </NCard>
    </div>

    <NModal v-model:show="showModal" preset="card" :title="editingId ? '编辑目标' : '新建并行目标'" style="width: min(480px, 94vw)">
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div>
          <label class="field-label">目标名称 *</label>
          <NInput v-model:value="form.title" placeholder="例如：通过 PMP 认证 / 减重 5kg / 存满应急金" />
        </div>
        <div>
          <label class="field-label">目标说明</label>
          <NInput v-model:value="form.description" type="textarea" :rows="2" placeholder="为什么要做、衡量标准是什么" />
        </div>
        <div class="grid-2">
          <div>
            <label class="field-label">分类</label>
            <NSelect v-model:value="form.category" :options="catOptions" />
          </div>
          <div>
            <label class="field-label">状态</label>
            <NSelect v-model:value="form.status" :options="statusOptions" />
          </div>
        </div>
        <div>
          <label class="field-label">目标截止日期</label>
          <input v-model="form.deadline" type="date" class="field" />
        </div>
        <div class="modal-actions">
          <NButton @click="showModal = false">取消</NButton>
          <NButton type="primary" :disabled="!form.title.trim()" @click="saveGoal">保存</NButton>
        </div>
      </div>
    </NModal>
  </div>
</template>

<style scoped>
.subtask-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  padding: 6px 10px;
  border-radius: 8px;
  background: var(--bg-soft);
}
</style>
