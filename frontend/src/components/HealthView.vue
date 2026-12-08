<script setup>
import { computed, ref } from 'vue'
import {
  NButton,
  NCard,
  NEmpty,
  NInput,
  NInputNumber,
  NModal,
  NSelect,
  NTab,
  NTabs,
  NTag,
  useMessage,
} from 'naive-ui'
import { api } from '../api/client'

const props = defineProps({
  profile: { type: Object, required: true },
  medicalRecords: { type: Array, required: true },
  workouts: { type: Array, required: true },
})

const emit = defineEmits([
  'update-profile',
  'create-medical',
  'update-medical',
  'delete-medical',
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
  { value: 'OUTPATIENT', label: '门诊就医' },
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
  hospital: '',
  department: '',
  symptoms: '',
  diagnosis: '',
  medications: '',
  followUpDate: '',
  attachments: [],
  notes: '',
})

function openCreateMedical() {
  editingMedicalId.value = null
  medicalForm.value = {
    visitDate: new Date().toISOString().slice(0, 10),
    recordType: 'OUTPATIENT',
    hospital: '',
    department: '',
    symptoms: '',
    diagnosis: '',
    medications: '',
    followUpDate: '',
    attachments: [],
    notes: '',
  }
  showMedicalModal.value = true
}

function openEditMedical(rec) {
  editingMedicalId.value = rec.id
  medicalForm.value = {
    visitDate: rec.visitDate || '',
    recordType: rec.recordType || 'OUTPATIENT',
    hospital: rec.hospital || '',
    department: rec.department || '',
    symptoms: rec.symptoms || '',
    diagnosis: rec.diagnosis || '',
    medications: rec.medications || '',
    followUpDate: rec.followUpDate || '',
    attachments: parseAttachments(rec.attachmentUrls),
    notes: rec.notes || '',
  }
  showMedicalModal.value = true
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

function submitMedical() {
  if (!medicalForm.value.hospital.trim()) return
  const payload = {
    visitDate: medicalForm.value.visitDate || null,
    recordType: medicalForm.value.recordType,
    hospital: medicalForm.value.hospital.trim(),
    department: medicalForm.value.department.trim(),
    symptoms: medicalForm.value.symptoms.trim(),
    diagnosis: medicalForm.value.diagnosis.trim(),
    medications: medicalForm.value.medications.trim(),
    followUpDate: medicalForm.value.followUpDate || null,
    attachmentUrls: medicalForm.value.attachments.join(','),
    notes: medicalForm.value.notes.trim(),
  }
  if (editingMedicalId.value) {
    emit('update-medical', { id: editingMedicalId.value, ...payload })
  } else {
    emit('create-medical', payload)
  }
  showMedicalModal.value = false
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

    <!-- 域内分段切换：看病就医与体检档案 / 运动与体征记录 -->
    <div class="flex-between">
      <NTabs v-model:value="activeTab" type="segment" size="small" style="width: 340px; max-width: 100%">
        <NTab name="medical">就医与体检 ({{ medicalRecords.length }})</NTab>
        <NTab name="workouts">运动与体征 ({{ workouts.length }})</NTab>
      </NTabs>

      <div class="flex-row" style="gap: 8px">
        <NButton v-if="activeTab === 'medical'" type="primary" size="small" @click="openCreateMedical">
          + 记录就医 / 体检
        </NButton>
        <NButton v-else type="primary" size="small" @click="openCreateWorkout">
          + 记录本次运动
        </NButton>
      </div>
    </div>

    <!-- Tab 1: 看病就医与体检档案 -->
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
          待复查提醒：{{ upcomingFollowUps.length }} 项（最近 {{ upcomingFollowUps[upcomingFollowUps.length - 1].followUpDate }}）
        </span>
      </div>

      <NCard v-if="filteredMedical.length === 0">
        <NEmpty description="暂无就医或体检记录，点击右上角「+ 记录就医 / 体检」归档" />
      </NCard>

      <div v-else style="display: flex; flex-direction: column; gap: 12px">
        <NCard v-for="rec in filteredMedical" :key="rec.id" :bordered="true" content-style="padding: 18px 20px;">
          <div class="flex-between-start" style="margin-bottom: 10px">
            <div style="min-width: 0">
              <div class="flex-row" style="gap: 8px; flex-wrap: wrap; margin-bottom: 4px">
                <NTag size="small" :type="recordTypeTag(rec.recordType)" :bordered="false">
                  {{ recordTypeLabel(rec.recordType) }}
                </NTag>
                <span style="font-size: 15px; font-weight: 600">{{ rec.hospital }}</span>
                <span v-if="rec.department" class="secondary" style="font-size: 13px">· {{ rec.department }}</span>
                <NTag v-if="rec.followUpDate" size="small" type="warning" :bordered="false" class="tnum">
                  复查日 {{ rec.followUpDate }}
                </NTag>
              </div>
              <div class="muted tnum" style="font-size: 12px">就诊日期：{{ rec.visitDate }}</div>
            </div>

            <div class="flex-row" style="gap: 6px; flex-shrink: 0">
              <NButton size="tiny" @click="openEditMedical(rec)">编辑</NButton>
              <NButton size="tiny" quaternary type="error" @click="emit('delete-medical', rec.id)">删除</NButton>
            </div>
          </div>

          <div class="grid-2" style="gap: 10px 18px; font-size: 13.5px">
            <div v-if="rec.symptoms">
              <span class="muted">症状/目的：</span>
              <span>{{ rec.symptoms }}</span>
            </div>
            <div v-if="rec.diagnosis">
              <span class="muted">诊断/结论：</span>
              <strong style="font-weight: 500">{{ rec.diagnosis }}</strong>
            </div>
            <div v-if="rec.medications" style="grid-column: 1 / -1">
              <span class="muted">处方/医嘱：</span>
              <span>{{ rec.medications }}</span>
            </div>
            <div v-if="rec.notes" style="grid-column: 1 / -1" class="secondary">
              <span class="muted">补充备注：</span>
              <span>{{ rec.notes }}</span>
            </div>
          </div>

          <!-- 化验单/处方附件展示 -->
          <div
            v-if="parseAttachments(rec.attachmentUrls).length > 0"
            style="display: flex; gap: 10px; flex-wrap: wrap; margin-top: 12px; padding-top: 12px; border-top: 1px solid var(--line)"
          >
            <a
              v-for="(url, idx) in parseAttachments(rec.attachmentUrls)"
              :key="idx"
              :href="url"
              target="_blank"
              rel="noopener noreferrer"
              class="panel-soft"
              style="display: inline-flex; align-items: center; gap: 8px; padding: 6px 10px; font-size: 12.5px; text-decoration: none; color: var(--brand-ink)"
            >
              <img
                v-if="isImageUrl(url)"
                :src="url"
                alt="医疗附件"
                style="width: 36px; height: 36px; object-fit: cover; border-radius: 4px; border: 1px solid var(--line)"
              />
              <span>附件 {{ idx + 1 }}（点击查看）</span>
            </a>
          </div>
        </NCard>
      </div>
    </template>

    <!-- Tab 2: 运动与体征记录 -->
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

    <!-- 弹窗 2：新增 / 编辑就医与体检记录 -->
    <NModal
      v-model:show="showMedicalModal"
      preset="card"
      :title="editingMedicalId ? '编辑就医 / 体检记录' : '新增就医 / 体检记录'"
      style="width: min(620px, 95vw)"
    >
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div class="grid-2">
          <div>
            <label class="field-label">就诊日期</label>
            <input v-model="medicalForm.visitDate" type="date" class="field" />
          </div>
          <div>
            <label class="field-label">记录类型</label>
            <NSelect v-model:value="medicalForm.recordType" :options="recordTypeOptions" />
          </div>
        </div>

        <div class="grid-2">
          <div>
            <label class="field-label">医院 / 体检机构 *</label>
            <NInput v-model:value="medicalForm.hospital" placeholder="例如：市第一人民医院" />
          </div>
          <div>
            <label class="field-label">科室</label>
            <NInput v-model:value="medicalForm.department" placeholder="例如：消化内科 / 口腔科 / 体检中心" />
          </div>
        </div>

        <div class="grid-2">
          <div>
            <label class="field-label">症状 / 就诊目的</label>
            <NInput v-model:value="medicalForm.symptoms" placeholder="例如：年度常规体检 / 智齿发炎" />
          </div>
          <div>
            <label class="field-label">下次复查日期（可选）</label>
            <input v-model="medicalForm.followUpDate" type="date" class="field" />
          </div>
        </div>

        <div>
          <label class="field-label">诊断结论 / 指标摘要</label>
          <NInput v-model:value="medicalForm.diagnosis" placeholder="医生诊断结论或关键异常指标" />
        </div>

        <div>
          <label class="field-label">处方用药与医嘱</label>
          <NInput v-model:value="medicalForm.medications" type="textarea" :rows="2" placeholder="药名、剂量、疗程或医生注意事项" />
        </div>

        <div>
          <label class="field-label">化验单 / 处方单附件（支持 PNG/JPG/WEBP/PDF）</label>
          <div class="flex-row" style="gap: 10px; flex-wrap: wrap">
            <label class="panel-soft" style="padding: 6px 12px; cursor: pointer; font-size: 13px">
              {{ uploadingFile ? '正在上传...' : '+ 上传检查单 / 处方图' }}
              <input
                type="file"
                accept=".png,.jpg,.jpeg,.webp,.gif,.pdf"
                style="display: none"
                :disabled="uploadingFile"
                @change="handleFileSelect"
              />
            </label>
            <div v-for="(url, idx) in medicalForm.attachments" :key="idx" class="flex-row" style="gap: 4px">
              <NTag size="small" closable @close="removeAttachment(idx)">附件 {{ idx + 1 }}</NTag>
            </div>
          </div>
        </div>

        <div>
          <label class="field-label">补充备注</label>
          <NInput v-model:value="medicalForm.notes" type="textarea" :rows="2" placeholder="主治医生、报销情况或复查准备事项" />
        </div>

        <div class="modal-actions">
          <NButton @click="showMedicalModal = false">取消</NButton>
          <NButton type="primary" :disabled="!medicalForm.hospital.trim()" @click="submitMedical">
            保存记录
          </NButton>
        </div>
      </div>
    </NModal>

    <!-- 弹窗 3：记录运动 -->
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
