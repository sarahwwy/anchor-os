<script setup>
import { computed, ref, watch } from 'vue'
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
import { ledgerApi } from '../api/ledger'
import MedicationStockWidget from './MedicationStockWidget.vue'
import HealthIndicatorView from './HealthIndicatorView.vue'
import DailyHealthPanel from './DailyHealthPanel.vue'

const props = defineProps({
  initialTab: { type: String, default: '' },
  profile: { type: Object, required: true },
  medicalCases: { type: Array, default: () => [] },
  medicalRecords: { type: Array, required: true },
  medications: { type: Array, default: () => [] },
  workouts: { type: Array, required: true },
})

const emit = defineEmits([
  'update-profile',
  'create-case',
  'update-case',
  'update-case-stage',
  'delete-case',
  'create-medical',
  'update-medical',
  'delete-medical',
  'create-medication',
  'update-medication',
  'delete-medication',
  'toggle-dose',
  'refresh-medications',
  'create-reminder',
  'create-workout',
  'delete-workout',
])

const message = useMessage()
const activeTab = ref(props.initialTab || 'cases')
watch(
  () => props.initialTab,
  (val) => {
    if (val) activeTab.value = val
  }
)
const caseStageFilter = ref('ALL')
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

// ==================== Medical Cases (长期病程流水线) ====================
const caseStages = [
  { key: 'INITIAL', label: '初诊排查', tagType: 'warning' },
  { key: 'TREATING', label: '治疗用药中', tagType: 'info' },
  { key: 'FOLLOW_UP', label: '复查随访中', tagType: 'info' },
  { key: 'RECOVERED', label: '已康复结案', tagType: 'success' },
]

const caseStageOptions = caseStages.map((s) => ({ value: s.key, label: s.label }))

const visitStageOptions = [
  { value: 'INITIAL', label: '初诊' },
  { value: 'EXAM', label: '专项检查' },
  { value: 'TREATMENT', label: '治疗操作' },
  { value: 'FOLLOW_UP', label: '复诊调药' },
  { value: 'RECHECK', label: '结案复查' },
]

function caseStageLabel(k) {
  return caseStages.find((s) => s.key === k)?.label || k
}

function caseStageTag(k) {
  return caseStages.find((s) => s.key === k)?.tagType || 'default'
}

function caseStageIndex(k) {
  const idx = caseStages.findIndex((s) => s.key === k)
  return idx >= 0 ? idx : 0
}

function visitStageLabel(k) {
  return visitStageOptions.find((s) => s.value === k)?.label || '就诊'
}

function visitStageTag(k) {
  return { INITIAL: 'warning', EXAM: 'info', TREATMENT: 'error', FOLLOW_UP: 'info', RECHECK: 'success' }[k] || 'default'
}

const filteredCases = computed(() => {
  if (caseStageFilter.value === 'ALL') return props.medicalCases
  return props.medicalCases.filter((c) => c.stage === caseStageFilter.value)
})

const caseSelectOptions = computed(() => [
  { value: null, label: '独立单次就诊 / 体检（不归属长期病程）' },
  ...props.medicalCases.map((c) => ({
    value: c.id,
    label: `${c.title}（${caseStageLabel(c.stage)}）`,
  })),
])

function caseTitleById(caseId) {
  if (!caseId) return null
  return props.medicalCases.find((c) => c.id === caseId)?.title || null
}

const showCaseModal = ref(false)
const editingCaseId = ref(null)
const caseForm = ref({
  title: '',
  stage: 'INITIAL',
  primaryHospital: '',
  primaryDepartment: '',
  primaryDoctor: '',
  startDate: '',
  nextFollowUpDate: '',
  summary: '',
  attentionNotes: '',
})

function openCreateCase() {
  editingCaseId.value = null
  caseForm.value = {
    title: '',
    stage: 'INITIAL',
    primaryHospital: '',
    primaryDepartment: '',
    primaryDoctor: '',
    startDate: new Date().toISOString().slice(0, 10),
    nextFollowUpDate: '',
    summary: '',
    attentionNotes: '',
  }
  showCaseModal.value = true
}

function openEditCase(c) {
  editingCaseId.value = c.id
  caseForm.value = {
    title: c.title || '',
    stage: c.stage || 'INITIAL',
    primaryHospital: c.primaryHospital || '',
    primaryDepartment: c.primaryDepartment || '',
    primaryDoctor: c.primaryDoctor || '',
    startDate: c.startDate || '',
    nextFollowUpDate: c.nextFollowUpDate || '',
    summary: c.summary || '',
    attentionNotes: c.attentionNotes || '',
  }
  showCaseModal.value = true
}

function submitCase() {
  if (!caseForm.value.title.trim()) return
  const payload = {
    title: caseForm.value.title.trim(),
    stage: caseForm.value.stage,
    primaryHospital: caseForm.value.primaryHospital.trim(),
    primaryDepartment: caseForm.value.primaryDepartment.trim(),
    primaryDoctor: caseForm.value.primaryDoctor.trim(),
    startDate: caseForm.value.startDate || null,
    nextFollowUpDate: caseForm.value.nextFollowUpDate || null,
    summary: caseForm.value.summary.trim(),
    attentionNotes: caseForm.value.attentionNotes.trim(),
  }
  if (editingCaseId.value) {
    emit('update-case', { id: editingCaseId.value, ...payload })
  } else {
    emit('create-case', payload)
  }
  showCaseModal.value = false
}

function addCaseFollowUpMemo(c) {
  emit('create-reminder', {
    title: `病程复查：${c.title}`,
    content: [
      c.primaryHospital ? `主诊医院：${c.primaryHospital} ${c.primaryDepartment || ''}` : '',
      c.primaryDoctor ? `主治医生：${c.primaryDoctor}` : '',
      c.attentionNotes ? `注意事项：${c.attentionNotes}` : '',
      '备忘：携带医保卡、历史检查报告与本次对比指标。',
    ]
      .filter(Boolean)
      .join('\n'),
    category: 'MEDICAL',
    remindDate: c.nextFollowUpDate || new Date().toISOString().slice(0, 10),
    remindTime: '09:00',
    repeatRule: 'NONE',
    priority: 'HIGH',
    pinned: true,
    attachmentUrls: '',
  })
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
  caseId: null,
  visitStage: 'INITIAL',
  visitDate: '',
  recordType: 'OUTPATIENT',
  diseaseName: '',
  hospital: '',
  department: '',
  doctorName: '',
  costAmount: null,
  symptoms: '',
  diagnosis: '',
  keyIndicators: '',
  medications: '',
  followUpDate: '',
  createFollowUpReminder: true,
  attachments: [],
  notes: '',
  inlineDrugs: [],
})

function openCreateMedical(presetCase = null) {
  editingMedicalId.value = null
  const isFollowUp = Boolean(presetCase && (presetCase.records?.length || 0) > 0)
  medicalForm.value = {
    caseId: presetCase ? presetCase.id : null,
    visitStage: isFollowUp ? 'FOLLOW_UP' : 'INITIAL',
    visitDate: new Date().toISOString().slice(0, 10),
    recordType:
      presetCase?.primaryDepartment?.includes('牙') || presetCase?.primaryHospital?.includes('口腔')
        ? 'DENTAL'
        : 'OUTPATIENT',
    diseaseName: presetCase ? `${presetCase.title}${isFollowUp ? ' · 复诊' : ''}` : '',
    hospital: presetCase?.primaryHospital || '',
    department: presetCase?.primaryDepartment || '',
    doctorName: presetCase?.primaryDoctor || '',
    costAmount: null,
    symptoms: '',
    diagnosis: '',
    keyIndicators: '',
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
    caseId: rec.caseId ?? null,
    visitStage: rec.visitStage || 'INITIAL',
    visitDate: rec.visitDate || '',
    recordType: rec.recordType || 'OUTPATIENT',
    diseaseName: rec.diseaseName || '',
    hospital: rec.hospital || '',
    department: rec.department || '',
    doctorName: rec.doctorName || '',
    costAmount: rec.costAmount ?? null,
    symptoms: rec.symptoms || '',
    diagnosis: rec.diagnosis || '',
    keyIndicators: rec.keyIndicators || '',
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
    caseId: medicalForm.value.caseId || null,
    visitStage: medicalForm.value.visitStage,
    visitDate: medicalForm.value.visitDate || null,
    recordType: medicalForm.value.recordType,
    diseaseName: medicalForm.value.diseaseName.trim(),
    hospital: medicalForm.value.hospital.trim(),
    department: medicalForm.value.department.trim(),
    doctorName: medicalForm.value.doctorName.trim(),
    costAmount: medicalForm.value.costAmount != null ? Number(medicalForm.value.costAmount) : null,
    symptoms: medicalForm.value.symptoms.trim(),
    diagnosis: medicalForm.value.diagnosis.trim(),
    keyIndicators: medicalForm.value.keyIndicators.trim(),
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
  stockQuantity: null,
  stockUnit: '片',
  dosePerIntake: 1,
  refillThresholdDays: 7,
  expiryDate: '',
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
    stockQuantity: null,
    stockUnit: '片',
    dosePerIntake: 1,
    refillThresholdDays: 7,
    expiryDate: '',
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
    stockQuantity: m.stockQuantity ?? null,
    stockUnit: m.stockUnit || '片',
    dosePerIntake: m.dosePerIntake ?? 1,
    refillThresholdDays: m.refillThresholdDays ?? 7,
    expiryDate: m.expiryDate || '',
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
    stockQuantity: medForm.value.stockQuantity ?? null,
    stockUnit: medForm.value.stockUnit?.trim() || null,
    dosePerIntake: medForm.value.dosePerIntake ?? 1,
    refillThresholdDays: medForm.value.refillThresholdDays ?? 7,
    expiryDate: medForm.value.expiryDate || null,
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

    <!-- 域内标签切换：日常健康 / 病程流水线 / 全部就诊 / 用药与吃法 / 指标趋势 / 运动与体征 -->
    <div class="flex-between" style="flex-wrap: wrap; gap: 10px">
      <NTabs v-model:value="activeTab" type="segment" size="small" style="width: 780px; max-width: 100%">
        <NTab name="daily">日常健康</NTab>
        <NTab name="cases">病程流水线 ({{ medicalCases.length }})</NTab>
        <NTab name="medical">全部就诊 ({{ medicalRecords.length }})</NTab>
        <NTab name="medications">用药与吃法 ({{ activeMedications.length }})</NTab>
        <NTab name="indicators">指标趋势</NTab>
        <NTab name="workouts">运动与体征 ({{ workouts.length }})</NTab>
      </NTabs>

      <div class="flex-row" style="gap: 8px">
        <NButton v-if="activeTab === 'cases'" type="primary" size="small" @click="openCreateCase">
          + 新建长期病程
        </NButton>
        <NButton v-else-if="activeTab === 'medical'" type="primary" size="small" @click="openCreateMedical(null)">
          + 记录看病 / 体检
        </NButton>
        <NButton v-else-if="activeTab === 'medications'" type="primary" size="small" @click="openCreateMed(null)">
          + 添加用药提醒
        </NButton>
        <NButton v-else-if="activeTab === 'workouts'" type="primary" size="small" @click="openCreateWorkout">
          + 记录本次运动
        </NButton>
      </div>
    </div>

    <!-- ==================== Tab 1: 长期病程 / 诊疗流水线 ==================== -->
    <template v-if="activeTab === 'cases'">
      <div class="flex-between" style="flex-wrap: wrap; gap: 10px">
        <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
          <NTag
            v-for="opt in [{ key: 'ALL', label: '全部病程' }, ...caseStages]"
            :key="opt.key"
            checkable
            :checked="caseStageFilter === opt.key"
            @update:checked="caseStageFilter = opt.key"
          >
            {{ opt.label }}
          </NTag>
        </div>
        <span class="muted" style="font-size: 12.5px">
          将同一疾病的初诊、化验、治疗与多次复诊串联成完整时间轴，随时追溯指标变化
        </span>
      </div>

      <NCard v-if="filteredCases.length === 0">
        <NEmpty description="暂无长期病程流水线，点击右上角「+ 新建长期病程」管理慢病、牙科或持续复诊疗程" />
      </NCard>

      <div v-else style="display: flex; flex-direction: column; gap: 18px">
        <NCard v-for="c in filteredCases" :key="c.id" :bordered="true" content-style="padding: 20px 22px;">
          <!-- 病程头部 -->
          <div class="flex-between-start" style="gap: 12px; margin-bottom: 14px; flex-wrap: wrap">
            <div style="min-width: 240px; flex: 1">
              <div class="flex-row" style="gap: 8px; flex-wrap: wrap; margin-bottom: 5px">
                <NTag size="small" :type="caseStageTag(c.stage)" :bordered="false">
                  {{ caseStageLabel(c.stage) }}
                </NTag>
                <h3 style="margin: 0; font-size: 17px; font-weight: 600">{{ c.title }}</h3>
                <NTag v-if="c.nextFollowUpDate && c.stage !== 'RECOVERED'" size="small" type="warning" :bordered="false" class="tnum">
                  下次复查 {{ c.nextFollowUpDate }}
                </NTag>
              </div>
              <div class="flex-row muted tnum" style="gap: 14px; font-size: 12.5px; flex-wrap: wrap">
                <span v-if="c.startDate">起病/首诊：{{ c.startDate }}</span>
                <span v-if="c.primaryHospital">主诊：<strong style="color: var(--ink-2); font-weight: 500">{{ c.primaryHospital }}</strong>{{ c.primaryDepartment ? ` · ${c.primaryDepartment}` : '' }}</span>
                <span v-if="c.primaryDoctor">医生：{{ c.primaryDoctor }}</span>
                <span>累计就诊 <strong style="color: var(--brand)">{{ c.visitCount }}</strong> 次</span>
                <span v-if="c.totalCost > 0">累计花费 <strong style="color: var(--ink-1)">¥{{ c.totalCost }}</strong></span>
              </div>
            </div>

            <div class="flex-row" style="gap: 6px; flex-shrink: 0; flex-wrap: wrap">
              <NButton size="tiny" type="primary" @click="openCreateMedical(c)">+ 追加复诊 / 检查</NButton>
              <NButton v-if="c.nextFollowUpDate" size="tiny" @click="addCaseFollowUpMemo(c)">+ 复查备忘</NButton>
              <NButton size="tiny" @click="openEditCase(c)">编辑病程</NButton>
              <NButton size="tiny" quaternary type="error" @click="emit('delete-case', c.id)">删除</NButton>
            </div>
          </div>

          <!-- 4 阶段可视化流水线进度条（可一键流转阶段） -->
          <div
            class="panel-soft"
            style="
              padding: 10px 14px;
              margin-bottom: 14px;
              display: grid;
              grid-template-columns: repeat(4, minmax(0, 1fr));
              gap: 8px;
            "
          >
            <button
              v-for="(st, idx) in caseStages"
              :key="st.key"
              type="button"
              style="
                display: flex;
                align-items: center;
                gap: 8px;
                padding: 7px 10px;
                border-radius: 8px;
                border: 1px solid;
                cursor: pointer;
                font-size: 12.5px;
                transition: all 0.15s ease;
              "
              :style="{
                borderColor: c.stage === st.key ? 'var(--brand)' : 'var(--line)',
                background:
                  c.stage === st.key
                    ? 'var(--brand-soft)'
                    : idx < caseStageIndex(c.stage)
                      ? 'var(--bg-surface)'
                      : 'transparent',
                color:
                  c.stage === st.key
                    ? 'var(--brand-ink)'
                    : idx < caseStageIndex(c.stage)
                      ? 'var(--ink-1)'
                      : 'var(--ink-3)',
                fontWeight: c.stage === st.key ? 600 : 400,
              }"
              @click="emit('update-case-stage', { id: c.id, stage: st.key })"
            >
              <span
                class="tnum"
                style="
                  width: 20px;
                  height: 20px;
                  border-radius: 999px;
                  display: inline-flex;
                  align-items: center;
                  justify-content: center;
                  font-size: 11px;
                  flex-shrink: 0;
                "
                :style="{
                  background:
                    idx <= caseStageIndex(c.stage) ? 'var(--brand)' : 'var(--bg-hover)',
                  color: idx <= caseStageIndex(c.stage) ? '#fff' : 'var(--ink-3)',
                }"
              >
                {{ idx < caseStageIndex(c.stage) ? '✓' : idx + 1 }}
              </span>
              <span style="overflow: hidden; text-overflow: ellipsis; white-space: nowrap">{{ st.label }}</span>
            </button>
          </div>

          <!-- 病程摘要与注意事项 -->
          <div v-if="c.summary || c.attentionNotes" class="grid-2" style="gap: 10px 18px; margin-bottom: 16px; font-size: 13px">
            <div v-if="c.summary" class="panel-soft" style="padding: 10px 12px">
              <div class="muted" style="font-size: 11.5px; margin-bottom: 3px">病程进展摘要</div>
              <div class="secondary" style="line-height: 1.55">{{ c.summary }}</div>
            </div>
            <div v-if="c.attentionNotes" class="panel-soft" style="padding: 10px 12px; border-left: 3px solid var(--brand)">
              <div class="muted" style="font-size: 11.5px; margin-bottom: 3px">长期医嘱 / 注意事项</div>
              <div style="line-height: 1.55">{{ c.attentionNotes }}</div>
            </div>
          </div>

          <!-- 纵向诊疗时间轴（串联历次就诊节点） -->
          <div>
            <div class="flex-between" style="margin-bottom: 10px">
              <span style="font-size: 13px; font-weight: 600">诊疗流水线记录（按时间推进）</span>
              <span class="muted tnum" style="font-size: 12px">共 {{ (c.records || []).length }} 个就诊节点</span>
            </div>

            <NEmpty
              v-if="!(c.records || []).length"
              description="该病程还没有关联的就诊记录，点击「+ 追加复诊 / 检查」录入首诊或检查节点"
              style="padding: 12px 0"
            />
            <div v-else style="position: relative; padding-left: 26px; display: flex; flex-direction: column; gap: 12px">
              <!-- 左侧贯穿连接竖线 -->
              <div
                style="
                  position: absolute;
                  left: 10px;
                  top: 12px;
                  bottom: 12px;
                  width: 2px;
                  background: var(--line);
                "
              ></div>

              <div
                v-for="(rec, idx) in c.records"
                :key="rec.id"
                style="
                  position: relative;
                  padding: 12px 14px;
                  border-radius: 10px;
                  border: 1px solid var(--line);
                  background: var(--bg-canvas);
                "
              >
                <!-- 序号节点圆点 -->
                <div
                  class="tnum"
                  style="
                    position: absolute;
                    left: -26px;
                    top: 14px;
                    width: 22px;
                    height: 22px;
                    border-radius: 999px;
                    background: var(--brand);
                    color: #fff;
                    font-size: 11px;
                    font-weight: 600;
                    display: flex;
                    align-items: center;
                    justify-content: center;
                    box-shadow: 0 0 0 3px var(--bg-surface);
                  "
                >
                  {{ idx + 1 }}
                </div>

                <div class="flex-between-start" style="gap: 8px; margin-bottom: 6px; flex-wrap: wrap">
                  <div class="flex-row" style="gap: 8px; flex-wrap: wrap">
                    <span class="tnum" style="font-size: 12.5px; font-weight: 600; color: var(--brand-ink)">
                      {{ rec.visitDate }}
                    </span>
                    <NTag size="tiny" :type="visitStageTag(rec.visitStage)" :bordered="false">
                      {{ visitStageLabel(rec.visitStage) }}
                    </NTag>
                    <strong style="font-size: 14px">{{ rec.diseaseName || rec.diagnosis || rec.hospital }}</strong>
                    <span v-if="rec.costAmount != null" class="muted tnum" style="font-size: 12px">¥{{ rec.costAmount }}</span>
                  </div>

                  <div class="flex-row" style="gap: 4px; flex-shrink: 0">
                    <NButton size="tiny" secondary type="primary" @click="openCreateMed(rec.id)">+ 处方药</NButton>
                    <NButton size="tiny" quaternary @click="openEditMedical(rec)">编辑</NButton>
                    <NButton size="tiny" quaternary type="error" @click="emit('delete-medical', rec.id)">删</NButton>
                  </div>
                </div>

                <div class="muted" style="font-size: 12px; margin-bottom: 6px">
                  {{ rec.hospital }}<template v-if="rec.department"> · {{ rec.department }}</template>
                  <template v-if="rec.doctorName"> · 医生：{{ rec.doctorName }}</template>
                  <template v-if="rec.followUpDate"> · 约定复查：{{ rec.followUpDate }}</template>
                </div>

                <!-- 关键化验 / 影像指标对比条 -->
                <div
                  v-if="rec.keyIndicators"
                  style="
                    padding: 6px 10px;
                    border-radius: 6px;
                    background: var(--brand-soft);
                    color: var(--brand-ink);
                    font-size: 12.5px;
                    margin-bottom: 6px;
                    font-weight: 500;
                  "
                >
                  关键指标 / 检查结果：{{ rec.keyIndicators }}
                </div>

                <div style="font-size: 13px; display: flex; flex-direction: column; gap: 3px">
                  <div v-if="rec.diagnosis"><span class="muted">诊断/处置：</span>{{ rec.diagnosis }}</div>
                  <div v-if="rec.medications"><span class="muted">用药/治疗：</span>{{ rec.medications }}</div>
                  <div v-if="rec.notes" class="secondary"><span class="muted">备注：</span>{{ rec.notes }}</div>
                </div>

                <!-- 本节点关联的结构化处方药 -->
                <div
                  v-if="linkedMedicationsFor(rec.id).length > 0"
                  class="flex-row"
                  style="gap: 6px; flex-wrap: wrap; margin-top: 8px"
                >
                  <NTag
                    v-for="m in linkedMedicationsFor(rec.id)"
                    :key="m.id"
                    size="small"
                    type="info"
                    :bordered="false"
                  >
                    💊 {{ m.drugName }}（{{ m.dosage }} · {{ m.frequency }}）
                  </NTag>
                </div>

                <!-- 附件缩略图灯箱 -->
                <div v-if="parseAttachments(rec.attachmentUrls).length > 0" style="display: flex; gap: 8px; flex-wrap: wrap; margin-top: 8px">
                  <NImageGroup>
                    <template v-for="(url, aIdx) in parseAttachments(rec.attachmentUrls)" :key="aIdx">
                      <NImage
                        v-if="isImageUrl(url)"
                        :src="url"
                        width="56"
                        height="56"
                        object-fit="cover"
                        style="border-radius: 6px; border: 1px solid var(--line)"
                      />
                      <a
                        v-else
                        :href="url"
                        target="_blank"
                        rel="noopener noreferrer"
                        class="panel-soft"
                        style="padding: 4px 8px; font-size: 12px; text-decoration: none; color: var(--brand-ink)"
                      >
                        附件 {{ aIdx + 1 }}
                      </a>
                    </template>
                  </NImageGroup>
                </div>
              </div>
            </div>
          </div>
        </NCard>
      </div>
    </template>

    <!-- ==================== Tab 2: 全部就诊与体检总览 ==================== -->
    <template v-else-if="activeTab === 'medical'">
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
                <NTag v-if="rec.visitStage" size="small" :type="visitStageTag(rec.visitStage)" :bordered="false">
                  {{ visitStageLabel(rec.visitStage) }}
                </NTag>
                <span style="font-size: 16px; font-weight: 600">
                  {{ rec.diseaseName || rec.diagnosis || rec.hospital }}
                </span>
                <NTag
                  v-if="caseTitleById(rec.caseId)"
                  size="small"
                  type="info"
                  :bordered="false"
                  style="cursor: pointer"
                  @click="activeTab = 'cases'"
                >
                  病程：{{ caseTitleById(rec.caseId) }}
                </NTag>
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
              <NButton
                v-if="rec.costAmount && rec.costAmount > 0"
                size="tiny"
                secondary
                type="primary"
                @click="async () => {
                  try {
                    const r = await ledgerApi.syncFromMedical(rec.id, {})
                    if (r.alreadySynced && !r.updated) {
                      await ledgerApi.syncFromMedical(rec.id, { updateIfExists: true })
                      message.success('已更新对应的记账流水')
                    } else {
                      message.success('已同步到记账（医疗支出）')
                    }
                  } catch (e) { message.error(e.message) }
                }"
              >
                同步到记账
              </NButton>
              <NButton size="tiny" secondary type="primary" @click="openCreateMed(rec.id)">+ 添处方药</NButton>
              <NButton v-if="rec.followUpDate" size="tiny" @click="addFollowUpMemo(rec)">+ 复查备忘</NButton>
              <NButton size="tiny" @click="openEditMedical(rec)">编辑</NButton>
              <NButton size="tiny" quaternary type="error" @click="emit('delete-medical', rec.id)">删除</NButton>
            </div>
          </div>

          <div
            v-if="rec.keyIndicators"
            style="
              padding: 6px 10px;
              border-radius: 6px;
              background: var(--brand-soft);
              color: var(--brand-ink);
              font-size: 12.5px;
              margin-bottom: 8px;
              font-weight: 500;
            "
          >
            关键指标 / 检查结果：{{ rec.keyIndicators }}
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

          <!-- 化验单 / 处方 / 药盒附件 -->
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

    <!-- ==================== Tab 3: 用药与吃法提醒 ==================== -->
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

          <MedicationStockWidget :plan="m" @updated="emit('refresh-medications')" />
        </NCard>
      </div>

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

    <!-- Tab 0: 日常轻健康打卡与标准 -->
    <DailyHealthPanel v-else-if="activeTab === 'daily'" />

    <!-- Tab 4: 体检指标趋势 -->
    <HealthIndicatorView v-else-if="activeTab === 'indicators'" />

    <!-- ==================== Tab 5: 运动与体征记录 ==================== -->
    <template v-else-if="activeTab === 'workouts'">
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

    <!-- 弹窗 0：新建 / 编辑长期病程流水线 -->
    <NModal
      v-model:show="showCaseModal"
      preset="card"
      :title="editingCaseId ? '编辑长期病程' : '新建长期病程 / 诊疗流水线'"
      style="width: min(600px, 95vw)"
    >
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div class="grid-2">
          <div>
            <label class="field-label">病程专题名称 *</label>
            <NInput v-model:value="caseForm.title" placeholder="例如：甲状腺结节随访 / 左上磨牙根管治疗 / 慢性胃炎调理" />
          </div>
          <div>
            <label class="field-label">当前诊疗阶段</label>
            <NSelect v-model:value="caseForm.stage" :options="caseStageOptions" />
          </div>
        </div>

        <div class="grid-3">
          <div>
            <label class="field-label">主诊医院</label>
            <NInput v-model:value="caseForm.primaryHospital" placeholder="例如：市第一人民医院" />
          </div>
          <div>
            <label class="field-label">主诊科室</label>
            <NInput v-model:value="caseForm.primaryDepartment" placeholder="例如：内分泌科 / 口腔科" />
          </div>
          <div>
            <label class="field-label">主治医生</label>
            <NInput v-model:value="caseForm.primaryDoctor" placeholder="例如：陈明 医师" />
          </div>
        </div>

        <div class="grid-2">
          <div>
            <label class="field-label">起病 / 首诊日期</label>
            <input v-model="caseForm.startDate" type="date" class="field" />
          </div>
          <div>
            <label class="field-label">下次复查日期（可选）</label>
            <input v-model="caseForm.nextFollowUpDate" type="date" class="field" />
          </div>
        </div>

        <div>
          <label class="field-label">病程摘要 / 核心指标对比</label>
          <NInput
            v-model:value="caseForm.summary"
            type="textarea"
            :rows="2"
            placeholder="记录整体治疗方案、阶段目标或历次关键指标演变..."
          />
        </div>

        <div>
          <label class="field-label">长期医嘱 / 忌口与复查注意事项</label>
          <NInput
            v-model:value="caseForm.attentionNotes"
            type="textarea"
            :rows="2"
            placeholder="例如：复查前需空腹抽血、戴冠前避免啃咬硬物..."
          />
        </div>

        <div class="modal-actions">
          <NButton @click="showCaseModal = false">取消</NButton>
          <NButton type="primary" :disabled="!caseForm.title.trim()" @click="submitCase">保存病程</NButton>
        </div>
      </div>
    </NModal>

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

    <!-- 弹窗 2：新增 / 编辑看病就医档案（支持关联长期病程、就诊节点、关键指标、医生、处方药与附件） -->
    <NModal
      v-model:show="showMedicalModal"
      preset="card"
      :title="editingMedicalId ? '编辑看病 / 体检档案' : '新增看病 / 复诊记录'"
      style="width: min(700px, 96vw)"
    >
      <div style="display: flex; flex-direction: column; gap: 12px; max-height: 76vh; overflow-y: auto; padding-right: 4px">
        <div class="grid-2">
          <div>
            <label class="field-label">关联长期病程流水线（可选）</label>
            <NSelect v-model:value="medicalForm.caseId" :options="caseSelectOptions" />
          </div>
          <div>
            <label class="field-label">本次就诊节点定位</label>
            <NSelect v-model:value="medicalForm.visitStage" :options="visitStageOptions" />
          </div>
        </div>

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
            <label class="field-label">看什么病 / 本次主题</label>
            <NInput v-model:value="medicalForm.diseaseName" placeholder="例如：急性咽喉炎 / 二次根管复诊" />
          </div>
        </div>

        <div class="grid-3">
          <div>
            <label class="field-label">医院 / 机构 *</label>
            <NInput v-model:value="medicalForm.hospital" placeholder="例如：市第一人民医院" />
          </div>
          <div>
            <label class="field-label">科室</label>
            <NInput v-model:value="medicalForm.department" placeholder="例如：耳鼻喉科 / 口腔科" />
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
          <label class="field-label">本次关键化验 / 影像指标（便于病程时间轴纵向对比）</label>
          <NInput
            v-model:value="medicalForm.keyIndicators"
            placeholder="例如：结节 4.1x3.0mm · TSH 2.18 / 根充恰填 / 体温 37.1°C"
          />
        </div>

        <div>
          <label class="field-label">诊断结论 / 本次处置</label>
          <NInput v-model:value="medicalForm.diagnosis" placeholder="医生诊断结论或本次治疗操作" />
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
        <div class="grid-2">
          <div>
            <label class="field-label">当前库存（留空不管理）</label>
            <NInputNumber v-model:value="medForm.stockQuantity" :min="0" :precision="2" placeholder="如 30" style="width: 100%" />
          </div>
          <div>
            <label class="field-label">库存单位 / 每次用量</label>
            <div style="display: flex; gap: 6px">
              <NInput v-model:value="medForm.stockUnit" placeholder="片/粒/ml" />
              <NInputNumber v-model:value="medForm.dosePerIntake" :min="0.1" :precision="2" placeholder="1" style="width: 110px" />
            </div>
          </div>
        </div>
        <div class="grid-2">
          <div>
            <label class="field-label">补药提醒阈值（天）</label>
            <NInputNumber v-model:value="medForm.refillThresholdDays" :min="1" style="width: 100%" />
          </div>
          <div>
            <label class="field-label">药品有效期</label>
            <input v-model="medForm.expiryDate" type="date" class="field" />
          </div>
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
