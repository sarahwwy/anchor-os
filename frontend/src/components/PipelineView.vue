<script setup>
import { ref } from 'vue'

const props = defineProps({
  jobs: { type: Array, required: true },
})

const emit = defineEmits(['create-job', 'update-job', 'update-job-stage', 'push-job-today', 'delete-job'])

const viewMode = ref('board') // 'board' | 'table'
const jobDialogRef = ref(null)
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

function stageLabel(key) {
  return stages.find((s) => s.key === key)?.label || key
}

function jobsInStage(key) {
  return props.jobs.filter((j) => j.stage === key)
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
  jobDialogRef.value?.showModal()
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
  jobDialogRef.value?.showModal()
}

function closeDialog() {
  jobDialogRef.value?.close()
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
  closeDialog()
}

function pushToToday() {
  if (!jobForm.value.id) return
  emit('push-job-today', jobForm.value.id)
  closeDialog()
}

function deleteCurrentJob() {
  if (!jobForm.value.id) return
  emit('delete-job', jobForm.value.id)
  closeDialog()
}
</script>

<template>
  <div class="section-stack">
    <!-- 漏斗统计条 -->
    <div class="grid-4">
      <div v-for="st in stages" :key="st.key" class="card" style="padding: 16px 18px">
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
      </div>
    </div>

    <!-- 视图切换 + 新建 -->
    <div class="flex-between">
      <div class="seg-bar">
        <button type="button" class="seg-item" :class="{ active: viewMode === 'board' }" @click="viewMode = 'board'">
          看板视图
        </button>
        <button type="button" class="seg-item" :class="{ active: viewMode === 'table' }" @click="viewMode = 'table'">
          表格视图
        </button>
      </div>
      <button type="button" class="btn btn-primary btn-sm" @click="openAddDialog">+ 记录新投递</button>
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

          <article
            v-for="j in jobsInStage(st.key)"
            :key="j.id"
            class="card"
            style="padding: 14px; cursor: pointer; display: flex; flex-direction: column; gap: 10px"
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
              <span class="tag tag-WORK tnum">{{ j.matchScore }}%</span>
            </div>

            <div
              class="secondary"
              style="font-size: 12px; padding: 6px 10px; border-radius: 7px; background: var(--bg-canvas)"
            >
              {{ j.nextStep || '待补充下一步行动' }}
            </div>

            <div class="flex-between muted" style="font-size: 12px">
              <span>{{ j.salary || '面议' }}</span>
              <button
                v-if="st.next"
                type="button"
                class="btn btn-default btn-sm"
                @click.stop="emit('update-job-stage', { id: j.id, stage: st.next })"
              >
                推进 →
              </button>
              <span v-else class="tag tag-OK">意向</span>
            </div>
          </article>
        </div>
      </section>
    </div>

    <!-- 表格视图 -->
    <section v-else class="card" style="overflow: hidden">
      <div class="data-table-wrap">
        <table class="data-table">
          <thead>
            <tr style="background: var(--bg-canvas)">
              <th>公司与部门</th>
              <th>岗位</th>
              <th>阶段</th>
              <th>匹配度</th>
              <th>薪资</th>
              <th>下一步行动</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="jobs.length === 0">
              <td colspan="6" class="empty-box">暂无投递记录，点击右上角「记录新投递」开始。</td>
            </tr>
            <tr v-for="j in jobs" :key="j.id" class="clickable" @click="openEditDialog(j)">
              <td style="font-weight: 500">{{ j.company }}</td>
              <td class="secondary">{{ j.role }}</td>
              <td>
                <span class="tag" :class="j.stage === 'OFFER' ? 'tag-OK' : 'tag-WORK'">
                  {{ stageLabel(j.stage) }}
                </span>
              </td>
              <td class="tnum">{{ j.matchScore }}%</td>
              <td class="secondary">{{ j.salary || '面议' }}</td>
              <td class="secondary">{{ j.nextStep || '-' }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <!-- 岗位详情 / 新建原生弹窗 -->
    <dialog ref="jobDialogRef" class="aos-modal" closedby="any" aria-labelledby="job-modal-title">
      <form class="modal-body" @submit.prevent="saveJob">
        <div class="modal-head">
          <h1 id="job-modal-title" class="modal-title">
            {{ isEditing ? `${jobForm.company} · 岗位复盘` : '记录新投递岗位' }}
          </h1>
          <button type="button" class="btn btn-ghost btn-sm" aria-label="关闭" @click="closeDialog">✕</button>
        </div>

        <div class="grid-2" style="margin-bottom: 12px">
          <div>
            <label for="job-company" class="field-label">公司与部门</label>
            <input
              id="job-company"
              v-model="jobForm.company"
              type="text"
              required
              maxlength="100"
              class="field"
              placeholder="如：蚂蚁集团 · 基础技术"
            />
          </div>
          <div>
            <label for="job-role" class="field-label">岗位名称</label>
            <input
              id="job-role"
              v-model="jobForm.role"
              type="text"
              required
              maxlength="100"
              class="field"
              placeholder="Java 后端开发"
            />
          </div>
        </div>

        <div class="grid-3" style="margin-bottom: 12px">
          <div>
            <label for="job-stage" class="field-label">当前阶段</label>
            <select id="job-stage" v-model="jobForm.stage" class="field">
              <option v-for="st in stages" :key="st.key" :value="st.key">{{ st.label }}</option>
            </select>
          </div>
          <div>
            <label for="job-match" class="field-label">匹配度 (%)</label>
            <input id="job-match" v-model.number="jobForm.matchScore" type="number" min="1" max="100" class="field" />
          </div>
          <div>
            <label for="job-salary" class="field-label">薪资范围</label>
            <input id="job-salary" v-model="jobForm.salary" type="text" maxlength="60" class="field" placeholder="面议" />
          </div>
        </div>

        <div style="margin-bottom: 12px">
          <label for="job-next" class="field-label">下一步行动</label>
          <input id="job-next" v-model="jobForm.nextStep" type="text" maxlength="200" class="field" />
        </div>

        <div>
          <label for="job-notes" class="field-label">面试复盘与关键信息</label>
          <textarea
            id="job-notes"
            v-model="jobForm.notes"
            rows="4"
            maxlength="2000"
            class="field"
            placeholder="记录面试高频追问、卡壳点或团队反馈..."
          ></textarea>
        </div>

        <div class="flex-between" style="margin-top: 16px">
          <div class="flex-row">
            <button v-if="isEditing" type="button" class="btn btn-default btn-sm" @click="pushToToday">
              推下一步至今日聚焦
            </button>
            <button v-if="isEditing" type="button" class="btn btn-ghost btn-sm btn-danger-text" @click="deleteCurrentJob">
              删除
            </button>
          </div>
          <div class="flex-row">
            <button type="button" class="btn btn-default" @click="closeDialog">取消</button>
            <button type="submit" class="btn btn-primary">保存</button>
          </div>
        </div>
      </form>
    </dialog>
  </div>
</template>
