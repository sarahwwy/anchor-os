<script setup>
import { computed, ref } from 'vue'
import {
  NButton,
  NCard,
  NEmpty,
  NImage,
  NImageGroup,
  NInput,
  NInputNumber,
  NModal,
  NSelect,
  NSwitch,
  NTab,
  NTabs,
  NTag,
  useMessage,
} from 'naive-ui'
import { api } from '../api/client'

const props = defineProps({
  profile: { type: Object, required: true },
  medicalRecords: { type: Array, required: true },
  medications: { type: Array, default: () => [] },
  workouts: { type: Array, required: true },
})

const emit = defineEmits([
  'update-profile',
  'create-medical',
  'update-medical',
  'delete-medical',
  'create-medication',
  'update-medication',
  'delete-medication',
  'toggle-dose',
  'create-reminder',
  'create-workout',
  'delete-workout',
])

const message = useMessage()
const activeTab = ref('medical')
const medicalTypeFilter = ref('ALL')

// ==================== Health Profile Modal ====================
const showProfileModal = ref(false)
const profileForm = ref({
  bloodType: '',
  heightCm: null,
  weightKg: null,
  allergies: '',
  chronicConditions: '',
  regularMedications: '',
  emergencyContact: '',
})

const bmiText = computed(() => {
  const h = Number(props.profile?.heightCm)
  const w = Number(props.profile?.weightKg)
  if (!h || !w || h <= 0) return '未计算'
  const bmi = w / ((h / 100) * (h / 100))
  const label = bmi < 18.5 ? '偏轻' : bmi < 24 ? '正常' : bmi < 28 ? '偏重' : '偏高'
  return `${bmi.toFixed(1)} · ${label}`
})

function openProfileModal() {
  profileForm.value = {
    bloodType: props.profile?.bloodType || '',
    heightCm: props.profile?.heightCm ?? null,
    weightKg: props.profile?.weightKg ?? null,
    allergies: props.profile?.allergies || '',
    chronicConditions: props.profile?.chronicConditions || '',
    regularMedications: props.profile?.regularMedications || '',
    emergencyContact: props.profile?.emergencyContact || '',
  }
  showProfileModal.value = true
}

function submitProfile() {
  emit('update-profile', { ...profileForm.value })
  showProfileModal.value = false
}

// ==================== Medical Records ====================
const recordTypeOptions = [
  { value: 'OUTPATIENT', label: '门诊看病' },
  { value: 'CHECKUP', label: '年度体检' },
  { value: 'DENTAL', label: '口腔牙科' },
  { value: 'OTHER', label: '其他检查' },
]

function recordTypeLabel(t) {
  return recordTypeOptions.find((x) => x.value === t)?.label || t
}

function recordTypeTag(t) {
  return { OUTPATIENT: 'warning', CHECKUP: 'info', DENTAL: 'success', OTHER: 'default' }[t] || 'default'
}

const filteredMedical = computed(() => {
  if (medicalTypeFilter.value === 'ALL') return props.medicalRecords
  return props.medicalRecords.filter((r) => r.recordType === medicalTypeFilter.value)
})

const upcomingFollowUps = computed(() => {
  const today = new Date().toISOString().slice(0, 10)
  return props.medicalRecords.filter((r) => r.followUpDate && r.followUpDate >= today)
})

function linkedMedicationsFor(recordId) {
  return props.medications.filter((m) => m.medicalRecordId === recordId)
}

function parseAttachments(raw) {
  if (!raw) return []
  return raw
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean)
}

function isImageUrl(url) {
  return /\.(png|jpe?g|webp|gif)$/i.test(url)
}

const showMedicalModal = ref(false)
const editingMedicalId = ref(null)
const uploadingFile = ref(false)
const medicalForm = ref({
  visitDate: '',
  recordType: 'OUTPATIENT',
  diseaseName: '',
  hospital: '',
  department: '',
  doctorName: '',
  costAmount: null,
  symptoms: '',
  diagnosis: '',
  medications: '',
  followUpDate: '',
  createFollowUpReminder: true,
  attachments: [],
  notes: '',
  inlineDrugs: [],
})

function openCreateMedical() {
  editingMedicalId.value = null
  medicalForm.value = {
    visitDate: new Date().toISOString().slice(0, 10),
    recordType: 'OUTPATIENT',
    diseaseName: '',
    hospital: '',
    department: '',
    doctorName: '',
    costAmount: null,
    symptoms: '',
    diagnosis: '',
    medications: '',
    followUpDate: '',
    createFollowUpReminder: true,
    attachments: [],
    notes: '',
    inlineDrugs: [],
  }
  showMedicalModal.value = true
}

function openEditMedical(rec) {
  editingMedicalId.value = rec.id
  medicalForm.value = {
    visitDate: rec.visitDate || '',
    recordType: rec.recordType || 'OUTPATIENT',
    diseaseName: rec.diseaseName || '',
    hospital: rec.hospital || '',
    department: rec.department || '',
    doctorName: rec.doctorName || '',
    costAmount: rec.costAmount ?? null,
    symptoms: rec.symptoms || '',
    diagnosis: rec.diagnosis || '',
    medications: rec.medications || '',
    followUpDate: rec.followUpDate || '',
    createFollowUpReminder: false,
    attachments: parseAttachments(rec.attachmentUrls),
    notes: rec.notes || '',
    inlineDrugs: [],
  }
  showMedicalModal.value = true
}

function addInlineDrugRow() {
  medicalForm.value.inlineDrugs.push({
    drugName: '',
    dosage: '1 片',
    frequency: '每日 2 次',
    timingNote: '饭后半小时温水送服',
    remindTimes: '08:30,20:00',
    days: 7,
  })
}

function removeInlineDrugRow(idx) {
  medicalForm.value.inlineDrugs.splice(idx, 1)
}

async function handleFileSelect(e) {
  const file = e.target.files?.[0]
  if (!file) return
  uploadingFile.value = true
  try {
    const res = await api.uploadFile(file)
    medicalForm.value.attachments.push(res.url)
    message.success(`已上传附件：${res.originalName}`)
  } catch (err) {
    message.error(err.message || '附件上传失败')
  } finally {
    uploadingFile.value = false
    e.target.value = ''
  }
}

function removeAttachment(idx) {
  medicalForm.value.attachments.splice(idx, 1)
}

function addDaysIso(baseIso, days) {
  if (!days || days <= 0) return null
  const d = baseIso ? new Date(baseIso) : new Date()
  d.setDate(d.getDate() + Number(days))
  return d.toISOString().slice(0, 10)
}

function submitMedical() {
  if (!medicalForm.value.hospital.trim()) return
  const payload = {
    visitDate: medicalForm.value.visitDate || null,
    recordType: medicalForm.value.recordType,
    diseaseName: medicalForm.value.diseaseName.trim(),
    hospital: medicalForm.value.hospital.trim(),
    department: medicalForm.value.department.trim(),
    doctorName: medicalForm.value.doctorName.trim(),
    costAmount: medicalForm.value.costAmount != null ? Number(medicalForm.value.costAmount) : null,
    symptoms: medicalForm.value.symptoms.trim(),
    diagnosis: medicalForm.value.diagnosis.trim(),
    medications: medicalForm.value.medications.trim(),
    followUpDate: medicalForm.value.followUpDate || null,
    attachmentUrls: medicalForm.value.attachments.join(','),
    notes: medicalForm.value.notes.trim(),
  }

  const validDrugs = medicalForm.value.inlineDrugs
    .filter((d) => d.drugName && d.drugName.trim())
    .map((d) => ({
      drugName: d.drugName.trim(),
      dosage: d.dosage?.trim() || '',
      frequency: d.frequency?.trim() || '',
      timingNote: d.timingNote?.trim() || '',
      remindTimes: d.remindTimes?.trim() || '08:30,20:00',
      startDate: medicalForm.value.visitDate || new Date().toISOString().slice(0, 10),
      endDate: addDaysIso(medicalForm.value.visitDate, d.days),
      active: true,
      notes: `${payload.hospital} ${payload.doctorName || ''}`.trim(),
    }))

  if (editingMedicalId.value) {
    emit('update-medical', { id: editingMedicalId.value, ...payload, inlineDrugs: validDrugs })
  } else {
    emit('create-medical', {
      ...payload,
      inlineDrugs: validDrugs,
      createFollowUpReminder: Boolean(medicalForm.value.createFollowUpReminder && payload.followUpDate),
    })
  }
  showMedicalModal.value = false
}

function addFollowUpMemo(rec) {
  const title = `复查提醒：${rec.diseaseName || rec.diagnosis || rec.hospital}`
  const content = [
    `医院：${rec.hospital}${rec.department ? ' · ' + rec.department : ''}`,
    rec.doctorName ? `医生：${rec.doctorName}` : '',
    rec.notes ? `医嘱备注：${rec.notes}` : '',
    '备忘：携带医保卡、上次检查报告与处方单。',
  ]
    .filter(Boolean)
    .join('\n')
  emit('create-reminder', {
    title,
    content,
    category: 'MEDICAL',
    remindDate: rec.followUpDate || new Date().toISOString().slice(0, 10),
    remindTime: '09:00',
    repeatRule: 'NONE',
    priority: 'HIGH',
    pinned: true,
    attachmentUrls: rec.attachmentUrls || '',
  })
}

// ==================== Medications Tab ====================
const activeMedications = computed(() => props.medications.filter((m) => m.active))
const archivedMedications = computed(() => props.medications.filter((m) => !m.active))

const medStats = computed(() => {
  let totalSlots = 0
  let doneSlots = 0
  for (const m of activeMedications.value) {
    const slots = m.slots || ['全天']
    totalSlots += slots.length
    doneSlots += slots.filter((s) => (m.todayTakenSlots || []).includes(s)).length
  }
  return {
    activeCount: activeMedications.value.length,
    totalSlots,
    doneSlots,
  }
})

function courseRemainingText(endDate) {
  if (!endDate) return '长期 / 日常服用'
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  const [y, m, d] = String(endDate).split('-').map(Number)
  if (!y || !m || !d) return `至 ${endDate}`
  const diff = Math.round((new Date(y, m - 1, d) - today) / (1000 * 60 * 60 * 24))
  if (diff < 0) return `疗程已于 ${endDate} 结束`
  if (diff === 0) return '今天为疗程最后一天'
  return `剩余 ${diff} 天（至 ${endDate}）`
}

const showMedModal = ref(false)
const editingMedId = ref(null)
const medForm = ref({
  medicalRecordId: null,
  drugName: '',
  dosage: '1 片',
  frequency: '每日 2 次',
  timingNote: '饭后半小时温水送服',
  remindTimes: '08:30,20:00',
  startDate: '',
  endDate: '',
  active: true,
  notes: '',
})

const medicalRecordSelectOptions = computed(() => [
  { value: null, label: '独立日常用药 / 营养补剂（不关联就诊）' },
  ...props.medicalRecords.map((r) => ({
    value: r.id,
    label: `${r.visitDate} · ${r.diseaseName || r.diagnosis || r.hospital}（${r.hospital}）`,
  })),
])

function openCreateMed(linkedRecordId = null) {
  editingMedId.value = null
  medForm.value = {
    medicalRecordId: linkedRecordId,
    drugName: '',
    dosage: '1 片',
    frequency: '每日 2 次',
    timingNote: '饭后半小时温水送服',
    remindTimes: '08:30,20:00',
    startDate: new Date().toISOString().slice(0, 10),
    endDate: '',
    active: true,
    notes: '',
  }
  showMedModal.value = true
}

function openEditMed(m) {
  editingMedId.value = m.id
  medForm.value = {
    medicalRecordId: m.medicalRecordId ?? null,
    drugName: m.drugName || '',
    dosage: m.dosage || '',
    frequency: m.frequency || '',
    timingNote: m.timingNote || '',
    remindTimes: m.remindTimes || '',
    startDate: m.startDate || '',
    endDate: m.endDate || '',
    active: Boolean(m.active),
    notes: m.notes || '',
  }
  showMedModal.value = true
}

function submitMed() {
  if (!medForm.value.drugName.trim()) return
  const payload = {
    medicalRecordId: medForm.value.medicalRecordId || null,
    drugName: medForm.value.drugName.trim(),
    dosage: medForm.value.dosage.trim(),
    frequency: medForm.value.frequency.trim(),
    timingNote: medForm.value.timingNote.trim(),
    remindTimes: medForm.value.remindTimes.trim(),
    startDate: medForm.value.startDate || null,
    endDate: medForm.value.endDate || null,
    active: Boolean(medForm.value.active),
    notes: medForm.value.notes.trim(),
  }
  if (editingMedId.value) {
    emit('update-medication', { id: editingMedId.value, ...payload })
  } else {
    emit('create-medication', payload)
  }
  showMedModal.value = false
}

function toggleMedActive(m) {
  emit('update-medication', {
    id: m.id,
    medicalRecordId: m.medicalRecordId ?? null,
    drugName: m.drugName,
    dosage: m.dosage || '',
    frequency: m.frequency || '',
    timingNote: m.timingNote || '',
    remindTimes: m.remindTimes || '',
    startDate: m.startDate || null,
    endDate: m.endDate || null,
    active: !m.active,
    notes: m.notes || '',
  })
}

// ==================== Workouts ====================
const intensityOptions = [
  { value: 'LOW', label: '低强度 · 舒缓' },
  { value: 'MEDIUM', label: '中强度 · 有氧/塑形' },
  { value: 'HIGH', label: '高强度 · 间歇/冲刺' },
]

function intensityLabel(v) {
  return { LOW: '低强度', MEDIUM: '中强度', HIGH: '高强度' }[v] || v
}

function intensityTag(v) {
  return { LOW: 'default', MEDIUM: 'info', HIGH: 'warning' }[v] || 'default'
}

const workoutStats = computed(() => {
  const totalCount = props.workouts.length
  const totalMinutes = props.workouts.reduce((sum, w) => sum + (w.durationMinutes || 0), 0)
  const totalCalories = props.workouts.reduce((sum, w) => sum + (w.calories || 0), 0)
  const latestWithWeight = props.workouts.find((w) => w.weightKg != null)
  return {
    totalCount,
    totalMinutes,
    totalCalories,
    latestWeight: latestWithWeight?.weightKg ?? props.profile?.weightKg ?? null,
  }
})

const showWorkoutModal = ref(false)
const workoutForm = ref({
  workoutDate: '',
  sportType: '跑步',
  durationMinutes: 35,
  intensity: 'MEDIUM',
  calories: 300,
  weightKg: null,
  feeling: '',
})

function openCreateWorkout() {
  workoutForm.value = {
    workoutDate: new Date().toISOString().slice(0, 10),
    sportType: '跑步',
    durationMinutes: 35,
    intensity: 'MEDIUM',
    calories: 300,
    weightKg: props.profile?.weightKg ?? null,
    feeling: '',
  }
  showWorkoutModal.value = true
}

function submitWorkout() {
  if (!workoutForm.value.sportType.trim()) return
  emit('create-workout', {
    workoutDate: workoutForm.value.workoutDate || null,
    sportType: workoutForm.value.sportType.trim(),
    durationMinutes: Number(workoutForm.value.durationMinutes) || 30,
    intensity: workoutForm.value.intensity,
    calories: workoutForm.value.calories ? Number(workoutForm.value.calories) : null,
    weightKg: workoutForm.value.weightKg ? Number(workoutForm.value.weightKg) : null,
    feeling: workoutForm.value.feeling.trim(),
  })
  showWorkoutModal.value = false
}
</script>

<template>
  <div class="section-stack">
    <!-- 顶部常驻：个人基础健康卡 -->
    <section class="panel-soft p-banner">
      <div class="flex-between-start" style="margin-bottom: 14px">
        <div>
          <div class="flex-row" style="margin-bottom: 6px; gap: 8px">
            <NTag size="small" type="info" :bordered="false">个人基础健康卡</NTag>
            <span class="muted" style="font-size: 12.5px">挂号就医时 1 秒查看过敏史与常用药</span>
          </div>
          <div class="flex-row tnum" style="gap: 18px; flex-wrap: wrap; font-size: 14px">
            <span>
              <span class="muted">血型：</span>
              <strong>{{ profile.bloodType || '未填' }}</strong>
            </span>
            <span>
              <span class="muted">身高/体重：</span>
              <strong>{{ profile.heightCm || '-' }} cm / {{ profile.weightKg || '-' }} kg</strong>
            </span>
            <span>
              <span class="muted">BMI：</span>
              <strong style="color: var(--brand)">{{ bmiText }}</strong>
            </span>
            <span v-if="profile.emergencyContact">
              <span class="muted">紧急联系人：</span>
              <strong>{{ profile.emergencyContact }}</strong>
            </span>
          </div>
        </div>
        <NButton size="small" @click="openProfileModal">编辑健康卡</NButton>
      </div>

      <div
        class="grid-3"
        style="gap: 12px; padding-top: 12px; border-top: 1px solid var(--line); font-size: 13px"
      >
        <div>
          <div class="muted" style="font-size: 12px; margin-bottom: 3px">药物/食物过敏史</div>
          <div :style="{ color: profile.allergies ? 'var(--warn-ink)' : 'var(--ink-2)', fontWeight: profile.allergies ? 500 : 400 }">
            {{ profile.allergies || '暂无记录' }}
          </div>
        </div>
        <div>
          <div class="muted" style="font-size: 12px; margin-bottom: 3px">既往病史 / 关注项</div>
          <div class="secondary">{{ profile.chronicConditions || '暂无记录' }}</div>
        </div>
        <div>
          <div class="muted" style="font-size: 12px; margin-bottom: 3px">常备 / 长期用药</div>
          <div class="secondary">{{ profile.regularMedications || '暂无记录' }}</div>
        </div>
      </div>
    </section>

    <!-- 域内 3 标签切换：就医与体检 / 用药与吃法提醒 / 运动与体征 -->
    <div class="flex-between" style="flex-wrap: wrap; gap: 10px">
      <NTabs v-model:value="activeTab" type="segment" size="small" style="width: 480px; max-width: 100%">
        <NTab name="medical">就医与体检 ({{ medicalRecords.length }})</NTab>
        <NTab name="medications">用药与吃法 ({{ activeMedications.length }})</NTab>
        <NTab name="workouts">运动与体征 ({{ workouts.length }})</NTab>
      </NTabs>

      <div class="flex-row" style="gap: 8px">
        <NButton v-if="activeTab === 'medical'" type="primary" size="small" @click="openCreateMedical">
          + 记录看病 / 体检
        </NButton>
        <NButton v-else-if="activeTab === 'medications'" type="primary" size="small" @click="openCreateMed(null)">
          + 添加用药提醒
        </NButton>
        <NButton v-else type="primary" size="small" @click="openCreateWorkout">
          + 记录本次运动
        </NButton>
      </div>
    </div>

    <!-- ==================== Tab 1: 看病就医与体检档案 ==================== -->
    <template v-if="activeTab === 'medical'">
      <div class="flex-between" style="flex-wrap: wrap; gap: 10px">
        <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
          <NTag
            v-for="opt in [{ value: 'ALL', label: '全部记录' }, ...recordTypeOptions]"
            :key="opt.value"
            checkable
            :checked="medicalTypeFilter === opt.value"
            @update:checked="medicalTypeFilter = opt.value"
          >
            {{ opt.label }}
          </NTag>
        </div>

        <span v-if="upcomingFollowUps.length > 0" class="tnum" style="font-size: 12.5px; color: var(--warn-ink)">
          待复查提醒：{{ upcomingFollowUps.length }} 项（最近 {{ upcomingFollowUps[0].followUpDate }}）
        </span>
      </div>

      <NCard v-if="filteredMedical.length === 0">
        <NEmpty description="暂无看病或体检记录，点击右上角「+ 记录看病 / 体检」归档" />
      </NCard>

      <div v-else style="display: flex; flex-direction: column; gap: 14px">
        <NCard v-for="rec in filteredMedical" :key="rec.id" :bordered="true" content-style="padding: 18px 20px;">
          <div class="flex-between-start" style="margin-bottom: 10px; gap: 10px">
            <div style="min-width: 0">
              <div class="flex-row" style="gap: 8px; flex-wrap: wrap; margin-bottom: 5px">
                <NTag size="small" :type="recordTypeTag(rec.recordType)" :bordered="false">
                  {{ recordTypeLabel(rec.recordType) }}
                </NTag>
                <span style="font-size: 16px; font-weight: 600">
                  {{ rec.diseaseName || rec.diagnosis || rec.hospital }}
                </span>
                <NTag v-if="rec.followUpDate" size="small" type="warning" :bordered="false" class="tnum">
                  复查日 {{ rec.followUpDate }}
                </NTag>
                <NTag v-if="rec.costAmount != null" size="small" :bordered="false" class="tnum">
                  ¥{{ rec.costAmount }}
                </NTag>
              </div>
              <div class="flex-row muted tnum" style="font-size: 12.5px; gap: 12px; flex-wrap: wrap">
                <span>就诊：{{ rec.visitDate }}</span>
                <span>医院：<strong style="color: var(--ink-2); font-weight: 500">{{ rec.hospital }}</strong></span>
                <span v-if="rec.department">科室：{{ rec.department }}</span>
                <span v-if="rec.doctorName">医生：<strong style="color: var(--ink-2); font-weight: 500">{{ rec.doctorName }}</strong></span>
              </div>
            </div>

            <div class="flex-row" style="gap: 6px; flex-shrink: 0; flex-wrap: wrap">
              <NButton size="tiny" secondary type="primary" @click="openCreateMed(rec.id)">+ 添处方药</NButton>
              <NButton v-if="rec.followUpDate" size="tiny" @click="addFollowUpMemo(rec)">+ 复查备忘</NButton>
              <NButton size="tiny" @click="openEditMedical(rec)">编辑</NButton>
              <NButton size="tiny" quaternary type="error" @click="emit('delete-medical', rec.id)">删除</NButton>
            </div>
          </div>

          <div class="grid-2" style="gap: 8px 18px; font-size: 13.5px">
            <div v-if="rec.symptoms">
              <span class="muted">症状 / 目的：</span>
              <span>{{ rec.symptoms }}</span>
            </div>
            <div v-if="rec.diagnosis">
              <span class="muted">诊断结论：</span>
              <strong style="font-weight: 500">{{ rec.diagnosis }}</strong>
            </div>
            <div v-if="rec.medications" style="grid-column: 1 / -1">
              <span class="muted">处方 / 医嘱：</span>
              <span>{{ rec.medications }}</span>
            </div>
            <div v-if="rec.notes" style="grid-column: 1 / -1" class="secondary">
              <span class="muted">医生叮嘱 / 备注：</span>
              <span>{{ rec.notes }}</span>
            </div>
          </div>

          <!-- 关联的结构化处方药与吃法 -->
          <div
            v-if="linkedMedicationsFor(rec.id).length > 0"
            class="panel-soft"
            style="margin-top: 12px; padding: 12px 14px"
          >
            <div class="flex-between" style="margin-bottom: 8px">
              <span style="font-size: 12.5px; font-weight: 600; color: var(--brand-ink)">
                本次开具处方药与吃法（{{ linkedMedicationsFor(rec.id).length }} 种）
              </span>
              <NButton text size="tiny" type="primary" @click="activeTab = 'medications'">去今日服药打卡 →</NButton>
            </div>
            <div style="display: flex; flex-direction: column; gap: 8px">
              <div
                v-for="m in linkedMedicationsFor(rec.id)"
                :key="m.id"
                style="display: flex; align-items: flex-start; justify-content: space-between; gap: 10px; flex-wrap: wrap; font-size: 13px"
              >
                <div>
                  <strong>{{ m.drugName }}</strong>
                  <span class="muted"> · {{ m.dosage }} · {{ m.frequency }}</span>
                  <div v-if="m.timingNote" class="secondary" style="font-size: 12.5px; margin-top: 2px">
                    怎么吃：{{ m.timingNote }}
                  </div>
                </div>
                <div class="flex-row" style="gap: 4px">
                  <NTag v-for="slot in m.slots || []" :key="slot" size="tiny" :type="m.active ? 'info' : 'default'" :bordered="false">
                    {{ slot }}
                  </NTag>
                </div>
              </div>
            </div>
          </div>

          <!-- 化验单 / 处方 / 药盒附件（支持大图灯箱预览） -->
          <div
            v-if="parseAttachments(rec.attachmentUrls).length > 0"
            style="display: flex; gap: 10px; flex-wrap: wrap; margin-top: 12px; padding-top: 12px; border-top: 1px solid var(--line)"
          >
            <NImageGroup>
              <template v-for="(url, idx) in parseAttachments(rec.attachmentUrls)" :key="idx">
                <div v-if="isImageUrl(url)" style="display: inline-flex; flex-direction: column; align-items: center; gap: 4px">
                  <NImage
                    :src="url"
                    width="72"
                    height="72"
                    object-fit="cover"
                    style="border-radius: 6px; border: 1px solid var(--line)"
                  />
                  <span class="muted" style="font-size: 11px">附件 {{ idx + 1 }}</span>
                </div>
                <a
                  v-else
                  :href="url"
                  target="_blank"
                  rel="noopener noreferrer"
                  class="panel-soft"
                  style="display: inline-flex; align-items: center; gap: 6px; padding: 8px 12px; font-size: 12.5px; text-decoration: none; color: var(--brand-ink)"
                >
                  PDF / 文件 {{ idx + 1 }}（点击打开）
                </a>
              </template>
            </NImageGroup>
          </div>
        </NCard>
      </div>
    </template>

    <!-- ==================== Tab 2: 用药与吃法提醒 ==================== -->
    <template v-else-if="activeTab === 'medications'">
      <div class="grid-3">
        <NCard :bordered="true" content-style="padding: 16px 18px;">
          <div class="muted" style="font-size: 12.5px">当前正在服用</div>
          <div class="tnum" style="font-size: 24px; font-weight: 600; color: var(--brand); margin-top: 4px">
            {{ medStats.activeCount }} <span class="muted" style="font-size: 13px; font-weight: 400">种药 / 补剂</span>
          </div>
        </NCard>
        <NCard :bordered="true" content-style="padding: 16px 18px;">
          <div class="muted" style="font-size: 12.5px">今日服药打卡进度</div>
          <div class="tnum" style="font-size: 24px; font-weight: 600; color: var(--ok-ink); margin-top: 4px">
            {{ medStats.doneSlots }} / {{ medStats.totalSlots }}
            <span class="muted" style="font-size: 13px; font-weight: 400">次</span>
          </div>
        </NCard>
        <NCard :bordered="true" content-style="padding: 16px 18px;">
          <div class="muted" style="font-size: 12.5px">服药原则</div>
          <div style="font-size: 14.5px; font-weight: 600; margin-top: 6px">明确剂量与饭前饭后</div>
          <div class="muted" style="font-size: 12px; margin-top: 3px">首页与顶部铃铛均可一键打卡</div>
        </NCard>
      </div>

      <NCard v-if="activeMedications.length === 0">
        <NEmpty description="当前没有正在服用的药物，点击右上角「+ 添加用药提醒」或从看病记录添加" />
      </NCard>

      <div v-else class="grid-2">
        <NCard v-for="m in activeMedications" :key="m.id" :bordered="true" content-style="padding: 18px 20px;">
          <div class="flex-between-start" style="margin-bottom: 8px; gap: 8px">
            <div>
              <div class="flex-row" style="gap: 8px; flex-wrap: wrap; margin-bottom: 4px">
                <strong style="font-size: 16px">{{ m.drugName }}</strong>
                <NTag size="small" type="info" :bordered="false">{{ m.dosage || '按医嘱' }}</NTag>
                <NTag v-if="m.frequency" size="small" :bordered="false">{{ m.frequency }}</NTag>
              </div>
              <div class="muted tnum" style="font-size: 12px">
                <span v-if="m.linkedDisease">针对：{{ m.linkedDisease }}</span>
                <span v-if="m.linkedHospital"> · {{ m.linkedHospital }}</span>
                <span v-if="m.linkedDisease || m.linkedHospital"> · </span>
                <span>{{ courseRemainingText(m.endDate) }}</span>
              </div>
            </div>
            <div class="flex-row" style="gap: 4px; flex-shrink: 0">
              <NButton size="tiny" @click="openEditMed(m)">编辑</NButton>
              <NButton size="tiny" quaternary @click="toggleMedActive(m)">停药</NButton>
              <NButton size="tiny" quaternary type="error" @click="emit('delete-medication', m.id)">删除</NButton>
            </div>
          </div>

          <div
            v-if="m.timingNote"
            class="panel-soft"
            style="padding: 10px 12px; font-size: 13px; margin-bottom: 12px; border-left: 3px solid var(--brand)"
          >
            <span class="muted">怎么吃 / 注意事项：</span>
            <strong style="font-weight: 500">{{ m.timingNote }}</strong>
          </div>

          <div>
            <div class="muted" style="font-size: 12px; margin-bottom: 6px">今日服药打卡</div>
            <div class="flex-row" style="gap: 8px; flex-wrap: wrap">
              <NButton
                v-for="slot in m.slots || ['全天']"
                :key="slot"
                size="small"
                :type="(m.todayTakenSlots || []).includes(slot) ? 'primary' : 'default'"
                :secondary="!(m.todayTakenSlots || []).includes(slot)"
                @click="emit('toggle-dose', { planId: m.id, slot })"
              >
                {{ (m.todayTakenSlots || []).includes(slot) ? `✓ ${slot} 已服` : `${slot} 打卡` }}
              </NButton>
            </div>
          </div>
        </NCard>
      </div>

      <!-- 已停药 / 历史用药 -->
      <NCard v-if="archivedMedications.length > 0" :bordered="true" content-style="padding: 16px 20px;">
        <div class="muted" style="font-size: 13px; font-weight: 600; margin-bottom: 10px">
          已停药 / 历史用药记录（{{ archivedMedications.length }}）
        </div>
        <div style="display: flex; flex-direction: column; gap: 8px">
          <div
            v-for="m in archivedMedications"
            :key="m.id"
            class="panel-soft flex-between"
            style="padding: 10px 12px; font-size: 13px"
          >
            <div>
              <strong style="color: var(--ink-2)">{{ m.drugName }}</strong>
              <span class="muted"> · {{ m.dosage }} · {{ m.timingNote }}</span>
            </div>
            <div class="flex-row" style="gap: 6px">
              <NButton size="tiny" @click="toggleMedActive(m)">重新启用</NButton>
              <NButton size="tiny" quaternary type="error" @click="emit('delete-medication', m.id)">删除</NButton>
            </div>
          </div>
        </div>
      </NCard>
    </template>

    <!-- ==================== Tab 3: 运动与体征记录 ==================== -->
    <template v-else>
      <div class="grid-3">
        <NCard :bordered="true" content-style="padding: 16px 18px;">
          <div class="muted" style="font-size: 12.5px">累计运动次数</div>
          <div class="tnum" style="font-size: 24px; font-weight: 600; margin-top: 4px; color: var(--brand)">
            {{ workoutStats.totalCount }} <span class="muted" style="font-size: 13px; font-weight: 400">次</span>
          </div>
        </NCard>
        <NCard :bordered="true" content-style="padding: 16px 18px;">
          <div class="muted" style="font-size: 12.5px">累计运动时长</div>
          <div class="tnum" style="font-size: 24px; font-weight: 600; margin-top: 4px">
            {{ workoutStats.totalMinutes }} <span class="muted" style="font-size: 13px; font-weight: 400">分钟</span>
          </div>
        </NCard>
        <NCard :bordered="true" content-style="padding: 16px 18px;">
          <div class="muted" style="font-size: 12.5px">最近体重 / 估算消耗</div>
          <div class="tnum" style="font-size: 20px; font-weight: 600; margin-top: 6px">
            {{ workoutStats.latestWeight ? `${workoutStats.latestWeight} kg` : '-' }}
            <span class="muted" style="font-size: 12.5px; font-weight: 400"> · {{ workoutStats.totalCalories }} kcal</span>
          </div>
        </NCard>
      </div>

      <NCard v-if="workouts.length === 0">
        <NEmpty description="还没有运动记录，动起来后记一笔吧" />
      </NCard>
      <div v-else class="grid-2">
        <NCard v-for="w in workouts" :key="w.id" :bordered="true" content-style="padding: 16px 18px;">
          <div class="flex-between" style="margin-bottom: 8px">
            <div class="flex-row" style="gap: 8px">
              <strong style="font-size: 15px">{{ w.sportType }}</strong>
              <NTag size="small" :type="intensityTag(w.intensity)" :bordered="false">
                {{ intensityLabel(w.intensity) }}
              </NTag>
            </div>
            <div class="flex-row" style="gap: 8px">
              <span class="muted tnum" style="font-size: 12px">{{ w.workoutDate }}</span>
              <NButton size="tiny" quaternary type="error" @click="emit('delete-workout', w.id)">删除</NButton>
            </div>
          </div>

          <div class="flex-row tnum secondary" style="gap: 14px; font-size: 13px; margin-bottom: 6px">
            <span>时长 <strong style="color: var(--ink-1)">{{ w.durationMinutes }}</strong> 分钟</span>
            <span v-if="w.calories">消耗 <strong style="color: var(--ink-1)">{{ w.calories }}</strong> kcal</span>
            <span v-if="w.weightKg">体重 <strong style="color: var(--ink-1)">{{ w.weightKg }}</strong> kg</span>
          </div>
          <div v-if="w.feeling" class="muted" style="font-size: 12.5px">{{ w.feeling }}</div>
        </NCard>
      </div>
    </template>

    <!-- 弹窗 1：编辑个人基础健康卡 -->
    <NModal v-model:show="showProfileModal" preset="card" title="编辑个人基础健康卡" style="width: min(540px, 94vw)">
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div class="grid-3">
          <div>
            <label class="field-label">血型</label>
            <NInput v-model:value="profileForm.bloodType" placeholder="例如 O型 / A型" />
          </div>
          <div>
            <label class="field-label">身高 (cm)</label>
            <NInputNumber v-model:value="profileForm.heightCm" :min="80" :max="250" style="width: 100%" />
          </div>
          <div>
            <label class="field-label">体重 (kg)</label>
            <NInputNumber v-model:value="profileForm.weightKg" :min="20" :max="250" :step="0.5" style="width: 100%" />
          </div>
        </div>
        <div>
          <label class="field-label">药物 / 食物过敏史</label>
          <NInput v-model:value="profileForm.allergies" placeholder="例如：青霉素过敏 / 暂无已知过敏" />
        </div>
        <div>
          <label class="field-label">既往病史 / 关注指标</label>
          <NInput v-model:value="profileForm.chronicConditions" placeholder="例如：轻度干眼、季节性鼻炎、甲状腺结节随访" />
        </div>
        <div>
          <label class="field-label">常备 / 长期用药</label>
          <NInput v-model:value="profileForm.regularMedications" placeholder="例如：维生素 D3、人工泪液" />
        </div>
        <div>
          <label class="field-label">紧急联系人</label>
          <NInput v-model:value="profileForm.emergencyContact" placeholder="姓名 + 关系 + 手机号" />
        </div>
        <div class="modal-actions">
          <NButton @click="showProfileModal = false">取消</NButton>
          <NButton type="primary" @click="submitProfile">保存健康卡</NButton>
        </div>
      </div>
    </NModal>

    <!-- 弹窗 2：新增 / 编辑看病就医档案（含医生、病症、内嵌处方药与附件上传） -->
    <NModal
      v-model:show="showMedicalModal"
      preset="card"
      :title="editingMedicalId ? '编辑看病 / 体检档案' : '新增看病 / 体检档案'"
      style="width: min(680px, 96vw)"
    >
      <div style="display: flex; flex-direction: column; gap: 12px; max-height: 75vh; overflow-y: auto; padding-right: 4px">
        <div class="grid-3">
          <div>
            <label class="field-label">就诊日期</label>
            <input v-model="medicalForm.visitDate" type="date" class="field" />
          </div>
          <div>
            <label class="field-label">类型</label>
            <NSelect v-model:value="medicalForm.recordType" :options="recordTypeOptions" />
          </div>
          <div>
            <label class="field-label">看什么病 / 主题</label>
            <NInput v-model:value="medicalForm.diseaseName" placeholder="例如：急性咽喉炎 / 胃炎" />
          </div>
        </div>

        <div class="grid-3">
          <div>
            <label class="field-label">医院 / 机构 *</label>
            <NInput v-model:value="medicalForm.hospital" placeholder="例如：市第一人民医院" />
          </div>
          <div>
            <label class="field-label">科室</label>
            <NInput v-model:value="medicalForm.department" placeholder="例如：耳鼻喉科 / 消化内科" />
          </div>
          <div>
            <label class="field-label">主治医生</label>
            <NInput v-model:value="medicalForm.doctorName" placeholder="例如：李华 副主任医师" />
          </div>
        </div>

        <div class="grid-3">
          <div>
            <label class="field-label">症状 / 就诊目的</label>
            <NInput v-model:value="medicalForm.symptoms" placeholder="例如：咽痛、干咳 3 天" />
          </div>
          <div>
            <label class="field-label">下次复查日期（可选）</label>
            <input v-model="medicalForm.followUpDate" type="date" class="field" />
          </div>
          <div>
            <label class="field-label">费用 (元，可选)</label>
            <NInputNumber v-model:value="medicalForm.costAmount" :min="0" :step="10" style="width: 100%" />
          </div>
        </div>

        <div>
          <label class="field-label">诊断结论 / 指标摘要</label>
          <NInput v-model:value="medicalForm.diagnosis" placeholder="医生诊断结论或关键异常指标" />
        </div>

        <div>
          <label class="field-label">处方与医嘱摘要</label>
          <NInput v-model:value="medicalForm.medications" type="textarea" :rows="2" placeholder="整体医嘱或开药概要" />
        </div>

        <!-- 结构化处方药与吃法（自动加入每日用药提醒） -->
        <div class="panel-soft" style="padding: 12px 14px">
          <div class="flex-between" style="margin-bottom: 8px">
            <div>
              <strong style="font-size: 13px">结构化处方药与吃法（自动生成每日服药提醒）</strong>
              <div class="muted" style="font-size: 12px">填好药名、剂量、怎么吃和提醒时间，保存后首页即可打卡</div>
            </div>
            <NButton size="tiny" type="primary" secondary @click="addInlineDrugRow">+ 添加一味药</NButton>
          </div>

          <div v-if="medicalForm.inlineDrugs.length > 0" style="display: flex; flex-direction: column; gap: 10px">
            <div
              v-for="(drug, idx) in medicalForm.inlineDrugs"
              :key="idx"
              style="padding: 10px; border-radius: 8px; background: var(--bg-surface); border: 1px solid var(--line)"
            >
              <div class="grid-3" style="gap: 8px; margin-bottom: 8px">
                <NInput v-model:value="drug.drugName" size="small" placeholder="药名 *（如 蓝芩口服液）" />
                <NInput v-model:value="drug.dosage" size="small" placeholder="每次剂量（如 2 支）" />
                <NInput v-model:value="drug.frequency" size="small" placeholder="频次（如 每日 3 次）" />
              </div>
              <div class="grid-3" style="gap: 8px">
                <NInput v-model:value="drug.timingNote" size="small" placeholder="怎么吃（如 饭后半小时温水服）" />
                <NInput v-model:value="drug.remindTimes" size="small" placeholder="提醒时间 08:30,20:00" />
                <div class="flex-row" style="gap: 6px">
                  <NInputNumber v-model:value="drug.days" size="small" :min="1" :max="180" style="flex: 1" />
                  <span class="muted" style="font-size: 12px">天</span>
                  <NButton size="tiny" quaternary type="error" @click="removeInlineDrugRow(idx)">删</NButton>
                </div>
              </div>
            </div>
          </div>
        </div>

        <!-- 化验单 / 处方单 / 药盒附件 -->
        <div>
          <label class="field-label">检查单 / 处方单 / 药盒拍照附件（支持 PNG/JPG/WEBP/PDF）</label>
          <div class="flex-row" style="gap: 10px; flex-wrap: wrap">
            <label class="panel-soft" style="padding: 6px 12px; cursor: pointer; font-size: 13px">
              {{ uploadingFile ? '正在上传...' : '+ 上传检查单 / 处方 / 药盒' }}
              <input
                type="file"
                accept=".png,.jpg,.jpeg,.webp,.gif,.pdf"
                style="display: none"
                :disabled="uploadingFile"
                @change="handleFileSelect"
              />
            </label>
            <div v-for="(url, idx) in medicalForm.attachments" :key="idx" class="flex-row" style="gap: 4px">
              <img
                v-if="isImageUrl(url)"
                :src="url"
                alt="缩略图"
                style="width: 32px; height: 32px; object-fit: cover; border-radius: 4px; border: 1px solid var(--line)"
              />
              <NTag size="small" closable @close="removeAttachment(idx)">附件 {{ idx + 1 }}</NTag>
            </div>
          </div>
        </div>

        <div v-if="!editingMedicalId && medicalForm.followUpDate" class="flex-row" style="gap: 8px">
          <NSwitch v-model:value="medicalForm.createFollowUpReminder" size="small" />
          <span class="secondary" style="font-size: 13px">同时在「提醒与备忘中心」创建一条复查备忘提醒</span>
        </div>

        <div>
          <label class="field-label">补充备注</label>
          <NInput v-model:value="medicalForm.notes" type="textarea" :rows="2" placeholder="忌口、报销情况、下次复查要问的问题..." />
        </div>

        <div class="modal-actions">
          <NButton @click="showMedicalModal = false">取消</NButton>
          <NButton type="primary" :disabled="!medicalForm.hospital.trim()" @click="submitMedical">
            保存就医档案
          </NButton>
        </div>
      </div>
    </NModal>

    <!-- 弹窗 3：新增 / 编辑结构化用药提醒 -->
    <NModal
      v-model:show="showMedModal"
      preset="card"
      :title="editingMedId ? '编辑用药与吃法方案' : '添加用药与吃法提醒'"
      style="width: min(560px, 95vw)"
    >
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div>
          <label class="field-label">关联看病记录（可选）</label>
          <NSelect v-model:value="medForm.medicalRecordId" :options="medicalRecordSelectOptions" />
        </div>

        <div class="grid-3">
          <div>
            <label class="field-label">药品名称 *</label>
            <NInput v-model:value="medForm.drugName" placeholder="例如：蓝芩口服液" />
          </div>
          <div>
            <label class="field-label">每次剂量</label>
            <NInput v-model:value="medForm.dosage" placeholder="例如：2 支 / 1 片" />
          </div>
          <div>
            <label class="field-label">服药频次</label>
            <NInput v-model:value="medForm.frequency" placeholder="例如：每日 3 次" />
          </div>
        </div>

        <div>
          <label class="field-label">怎么吃 / 服用注意事项</label>
          <NInput
            v-model:value="medForm.timingNote"
            placeholder="例如：饭后半小时温水送服，服药期间忌酒、忌辛辣"
          />
        </div>

        <div class="grid-3">
          <div>
            <label class="field-label">提醒时间点（逗号分隔）</label>
            <NInput v-model:value="medForm.remindTimes" placeholder="08:30,13:00,20:00" />
          </div>
          <div>
            <label class="field-label">开始日期</label>
            <input v-model="medForm.startDate" type="date" class="field" />
          </div>
          <div>
            <label class="field-label">疗程结束日（留空长期）</label>
            <input v-model="medForm.endDate" type="date" class="field" />
          </div>
        </div>

        <div class="flex-between">
          <div class="flex-row" style="gap: 8px">
            <NSwitch v-model:value="medForm.active" size="small" />
            <span class="secondary" style="font-size: 13px">当前正在服用（在首页与铃铛抽屉提醒打卡）</span>
          </div>
        </div>

        <div>
          <label class="field-label">备注</label>
          <NInput v-model:value="medForm.notes" placeholder="存放位置、副作用观察或医生说明" />
        </div>

        <div class="modal-actions">
          <NButton @click="showMedModal = false">取消</NButton>
          <NButton type="primary" :disabled="!medForm.drugName.trim()" @click="submitMed">保存用药方案</NButton>
        </div>
      </div>
    </NModal>

    <!-- 弹窗 4：记录运动 -->
    <NModal v-model:show="showWorkoutModal" preset="card" title="记录运动与体征" style="width: min(500px, 94vw)">
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div class="grid-2">
          <div>
            <label class="field-label">运动日期</label>
            <input v-model="workoutForm.workoutDate" type="date" class="field" />
          </div>
          <div>
            <label class="field-label">运动项目 *</label>
            <NInput v-model:value="workoutForm.sportType" placeholder="跑步 / 力量训练 / 游泳 / 瑜伽" />
          </div>
        </div>

        <div class="grid-3">
          <div>
            <label class="field-label">时长 (分钟)</label>
            <NInputNumber v-model:value="workoutForm.durationMinutes" :min="1" :max="600" style="width: 100%" />
          </div>
          <div>
            <label class="field-label">消耗 (kcal)</label>
            <NInputNumber v-model:value="workoutForm.calories" :min="0" :max="5000" style="width: 100%" />
          </div>
          <div>
            <label class="field-label">当日体重 (kg)</label>
            <NInputNumber v-model:value="workoutForm.weightKg" :min="20" :max="250" :step="0.2" style="width: 100%" />
          </div>
        </div>

        <div>
          <label class="field-label">运动强度</label>
          <NSelect v-model:value="workoutForm.intensity" :options="intensityOptions" />
        </div>

        <div>
          <label class="field-label">体感与备注</label>
          <NInput v-model:value="workoutForm.feeling" placeholder="例如：配速稳健，跑完精力明显回升" />
        </div>

        <div class="modal-actions">
          <NButton @click="showWorkoutModal = false">取消</NButton>
          <NButton type="primary" :disabled="!workoutForm.sportType.trim()" @click="submitWorkout">
            保存运动记录
          </NButton>
        </div>
      </div>
    </NModal>
  </div>
</template>
