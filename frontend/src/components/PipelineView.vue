<script setup>
import { h, ref } from 'vue'
import {
  NButton,
  NCard,
  NDataTable,
  NInput,
  NInputNumber,
  NModal,
  NSelect,
  NTabPane,
  NTabs,
  NTag,
} from 'naive-ui'

const props = defineProps({
  jobs: { type: Array, required: true },
})

const emit = defineEmits(['create-job', 'update-job', 'update-job-stage', 'push-job-today', 'delete-job'])

const viewMode = ref('board') // 'board' | 'table'
const showJobModal = ref(false)
const isEditing = ref(false)
const jobForm = ref({
  id: null,
  company: '',
  role: '',
  stage: 'APPLIED',
  matchScore: 85,
  salary: '',
  nextStep: '',
  notes: '',
})

const stages = [
  { key: 'APPLIED', label: '已投递', next: 'SCHEDULED' },
  { key: 'SCHEDULED', label: '约面中', next: 'INTERVIEW' },
  { key: 'INTERVIEW', label: '面试推进', next: 'OFFER' },
  { key: 'OFFER', label: 'Offer / 意向', next: null },
]

const stageSelectOptions = stages.map((s) => ({ value: s.key, label: s.label }))

function stageLabel(key) {
  return stages.find((s) => s.key === key)?.label || key
}

function jobsInStage(key) {
  return props.jobs.filter((j) => j.stage === key)
}

const tableColumns = [
  {
    title: '公司与部门',
    key: 'company',
    render: (row) => h('span', { style: 'font-weight: 500;' }, row.company),
  },
  { title: '岗位', key: 'role' },
  {
    title: '阶段',
    key: 'stage',
    width: 120,
    render: (row) =>
      h(
        NTag,
        { size: 'small', bordered: false, type: row.stage === 'OFFER' ? 'success' : 'info' },
        { default: () => stageLabel(row.stage) }
      ),
  },
  {
    title: '匹配度',
    key: 'matchScore',
    width: 90,
    render: (row) => h('span', { class: 'tnum' }, `${row.matchScore}%`),
  },
  {
    title: '薪资',
    key: 'salary',
    width: 130,
    render: (row) => row.salary || '面议',
  },
  {
    title: '下一步行动',
    key: 'nextStep',
    ellipsis: { tooltip: true },
    render: (row) => row.nextStep || '-',
  },
]

function rowProps(row) {
  return {
    style: 'cursor: pointer;',
    onClick: () => openEditDialog(row),
  }
}

function openAddDialog() {
  isEditing.value = false
  jobForm.value = {
    id: null,
    company: '',
    role: '',
    stage: 'APPLIED',
    matchScore: 85,
    salary: '',
    nextStep: '等待简历评估反馈',
    notes: '',
  }
  showJobModal.value = true
}

function openEditDialog(job) {
  isEditing.value = true
  jobForm.value = {
    id: job.id,
    company: job.company,
    role: job.role,
    stage: job.stage,
    matchScore: job.matchScore ?? 85,
    salary: job.salary || '',
    nextStep: job.nextStep || '',
    notes: job.notes || '',
  }
  showJobModal.value = true
}

function saveJob() {
  if (!jobForm.value.company.trim() || !jobForm.value.role.trim()) return
  const payload = {
    company: jobForm.value.company.trim(),
    role: jobForm.value.role.trim(),
    stage: jobForm.value.stage,
    matchScore: Number(jobForm.value.matchScore) || 85,
    salary: jobForm.value.salary.trim() || '面议',
    nextStep: jobForm.value.nextStep.trim(),
    notes: jobForm.value.notes.trim(),
  }
  if (isEditing.value && jobForm.value.id) {
    emit('update-job', { id: jobForm.value.id, ...payload })
  } else {
    emit('create-job', payload)
  }
  showJobModal.value = false
}

function pushToToday() {
  if (!jobForm.value.id) return
  emit('push-job-today', jobForm.value.id)
  showJobModal.value = false
}

function deleteCurrentJob() {
  if (!jobForm.value.id) return
  emit('delete-job', jobForm.value.id)
  showJobModal.value = false
}
</script>

<template>
  <div class="section-stack">
    <!-- 漏斗统计条 -->
    <div class="grid-4">
      <NCard v-for="st in stages" :key="st.key" :bordered="true" content-style="padding: 16px 18px;">
        <div class="flex-between" style="align-items: baseline">
          <span class="secondary" style="font-size: 13px">{{ st.label }}</span>
          <span
            class="tnum"
            :style="{
              fontSize: '22px',
              fontWeight: 600,
              color: st.key === 'OFFER' ? 'var(--ok-ink)' : 'var(--ink-1)',
            }"
          >
            {{ jobsInStage(st.key).length }}
          </span>
        </div>
      </NCard>
    </div>

    <!-- 视图切换 + 新建 -->
    <div class="flex-between">
      <NTabs v-model:value="viewMode" type="segment" size="small" style="width: 210px">
        <NTabPane name="board" tab="看板视图" />
        <NTabPane name="table" tab="表格视图" />
      </NTabs>
      <NButton type="primary" size="small" @click="openAddDialog">+ 记录新投递</NButton>
    </div>

    <!-- 看板视图 -->
    <div v-if="viewMode === 'board'" class="grid-4" style="align-items: start">
      <section v-for="st in stages" :key="st.key" class="panel-soft" style="padding: 12px">
        <div class="flex-between" style="padding: 2px 6px 10px">
          <span style="font-size: 13.5px; font-weight: 600">{{ st.label }}</span>
          <span class="muted tnum" style="font-size: 12px">{{ jobsInStage(st.key).length }}</span>
        </div>

        <div style="display: flex; flex-direction: column; gap: 10px">
          <div
            v-if="jobsInStage(st.key).length === 0"
            class="muted"
            style="
              padding: 22px 12px;
              text-align: center;
              font-size: 12.5px;
              border: 1px dashed var(--line-strong);
              border-radius: 10px;
            "
          >
            暂无岗位
          </div>

          <NCard
            v-for="j in jobsInStage(st.key)"
            :key="j.id"
            hoverable
            style="cursor: pointer"
            content-style="padding: 14px; display: flex; flex-direction: column; gap: 10px;"
            @click="openEditDialog(j)"
          >
            <div class="flex-between-start" style="gap: 8px">
              <div style="min-width: 0; flex: 1">
                <div
                  style="
                    font-weight: 600;
                    font-size: 13.5px;
                    overflow: hidden;
                    text-overflow: ellipsis;
                    white-space: nowrap;
                  "
                >
                  {{ j.company }}
                </div>
                <div
                  class="secondary"
                  style="font-size: 12.5px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap"
                >
                  {{ j.role }}
                </div>
              </div>
              <NTag size="small" type="info" :bordered="false" class="tnum">{{ j.matchScore }}%</NTag>
            </div>

            <div
              class="secondary"
              style="font-size: 12px; padding: 6px 10px; border-radius: 7px; background: var(--bg-canvas)"
            >
              {{ j.nextStep || '待补充下一步行动' }}
            </div>

            <div class="flex-between muted" style="font-size: 12px">
              <span>{{ j.salary || '面议' }}</span>
              <NButton
                v-if="st.next"
                size="tiny"
                @click.stop="emit('update-job-stage', { id: j.id, stage: st.next })"
              >
                推进 →
              </NButton>
              <NTag v-else size="small" type="success" :bordered="false">意向</NTag>
            </div>
          </NCard>
        </div>
      </section>
    </div>

    <!-- 表格视图 (Naive UI NDataTable) -->
    <NCard v-else :bordered="true" content-style="padding: 0; overflow: hidden;">
      <NDataTable
        :columns="tableColumns"
        :data="jobs"
        :row-key="(row) => row.id"
        :row-props="rowProps"
        :bordered="false"
        :scroll-x="680"
      />
    </NCard>

    <!-- 岗位详情 / 新建弹窗 (Naive UI NModal) -->
    <NModal
      v-model:show="showJobModal"
      preset="card"
      :title="isEditing ? `${jobForm.company} · 岗位复盘` : '记录新投递岗位'"
      style="width: min(560px, 94vw)"
    >
      <div style="display: flex; flex-direction: column; gap: 14px">
        <div class="grid-2">
          <div>
            <label class="field-label">公司与部门</label>
            <NInput v-model:value="jobForm.company" maxlength="100" placeholder="如：蚂蚁集团 · 基础技术" />
          </div>
          <div>
            <label class="field-label">岗位名称</label>
            <NInput v-model:value="jobForm.role" maxlength="100" placeholder="Java 后端开发" />
          </div>
        </div>

        <div class="grid-3">
          <div>
            <label class="field-label">当前阶段</label>
            <NSelect v-model:value="jobForm.stage" :options="stageSelectOptions" />
          </div>
          <div>
            <label class="field-label">匹配度 (%)</label>
            <NInputNumber v-model:value="jobForm.matchScore" :min="1" :max="100" style="width: 100%" />
          </div>
          <div>
            <label class="field-label">薪资范围</label>
            <NInput v-model:value="jobForm.salary" maxlength="60" placeholder="面议" />
          </div>
        </div>

        <div>
          <label class="field-label">下一步行动</label>
          <NInput v-model:value="jobForm.nextStep" maxlength="200" />
        </div>

        <div>
          <label class="field-label">面试复盘与关键信息</label>
          <NInput
            v-model:value="jobForm.notes"
            type="textarea"
            :rows="4"
            maxlength="2000"
            placeholder="记录面试高频追问、卡壳点或团队反馈..."
          />
        </div>

        <div class="flex-between" style="margin-top: 4px">
          <div class="flex-row">
            <NButton v-if="isEditing" size="small" @click="pushToToday">推下一步至今日聚焦</NButton>
            <NButton v-if="isEditing" quaternary type="error" size="small" @click="deleteCurrentJob">删除</NButton>
          </div>
          <div class="flex-row">
            <NButton @click="showJobModal = false">取消</NButton>
            <NButton
              type="primary"
              :disabled="!jobForm.company.trim() || !jobForm.role.trim()"
              @click="saveJob"
            >
              保存
            </NButton>
          </div>
        </div>
      </div>
    </NModal>
  </div>
</template>
