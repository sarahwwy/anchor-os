<script setup>
import { computed, ref } from 'vue'
import {
  NButton,
  NCard,
  NEmpty,
  NInput,
  NInputNumber,
  NModal,
  NRate,
  NSelect,
  NTab,
  NTabs,
  NTag,
  useMessage,
} from 'naive-ui'
import { api } from '../api/client'

const props = defineProps({
  habitMatrix: { type: Object, required: true },
  mediaItems: { type: Array, default: () => [] },
  travelTrips: { type: Array, default: () => [] },
})

const emit = defineEmits([
  'create-habit',
  'toggle-habit',
  'delete-habit',
  'create-media',
  'update-media',
  'delete-media',
  'create-trip',
  'update-trip',
  'delete-trip',
])

const message = useMessage()
const activeTab = ref('habits')

// ==================== Tab 1: Habits ====================
const newHabitName = ref('')
const dates = computed(() => props.habitMatrix?.dates || [])
const habits = computed(() => props.habitMatrix?.habits || [])

const totalChecks = computed(() =>
  habits.value.reduce((sum, h) => sum + (h.days || []).filter(Boolean).length, 0)
)
const maxChecks = computed(() => habits.value.length * Math.max(dates.value.length, 1))
const weeklyRate = computed(() =>
  habits.value.length === 0 ? 0 : Math.round((totalChecks.value / maxChecks.value) * 100)
)
const todayDoneCount = computed(
  () => habits.value.filter((h) => h.days?.[h.days.length - 1]).length
)

const weekdays = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']

function dayLabel(isoDate, idx) {
  if (idx === dates.value.length - 1) return '今天'
  const parts = String(isoDate).split('-').map(Number)
  if (parts.length !== 3) return isoDate
  const d = new Date(parts[0], parts[1] - 1, parts[2])
  return weekdays[d.getDay()]
}

function submitHabit() {
  const name = newHabitName.value.trim()
  if (!name) return
  emit('create-habit', { name, tag: '习惯', checkToday: true })
  newHabitName.value = ''
}

// ==================== Tab 2: Media Library (书影音馆) ====================
const mediaTypeFilter = ref('ALL')
const mediaStatusFilter = ref('ALL')

const mediaTypeOptions = [
  { value: 'BOOK', label: '书 · 阅读' },
  { value: 'MOVIE', label: '影 · 电影' },
  { value: 'SERIES', label: '剧 · 剧集' },
  { value: 'PODCAST', label: '音 · 播客' },
]

const mediaStatusOptions = [
  { value: 'WISH', label: '想看 / 想读' },
  { value: 'DOING', label: '在看 / 在读' },
  { value: 'DONE', label: '已看完' },
]

function mediaTypeLabel(t) {
  return { BOOK: '读书', MOVIE: '电影', SERIES: '剧集', PODCAST: '播客' }[t] || t
}

function mediaTypeTag(t) {
  return { BOOK: 'info', MOVIE: 'warning', SERIES: 'success', PODCAST: 'default' }[t] || 'default'
}

function mediaStatusLabel(s) {
  return { WISH: '想看', DOING: '在看', DONE: '已完结' }[s] || s
}

function mediaStatusTag(s) {
  return { WISH: 'default', DOING: 'info', DONE: 'success' }[s] || 'default'
}

const mediaStats = computed(() => {
  const done = props.mediaItems.filter((m) => m.status === 'DONE')
  const doing = props.mediaItems.filter((m) => m.status === 'DOING')
  const wish = props.mediaItems.filter((m) => m.status === 'WISH')
  const rated = props.mediaItems.filter((m) => (m.rating || 0) > 0)
  const avg = rated.length ? (rated.reduce((s, m) => s + m.rating, 0) / rated.length).toFixed(1) : '-'
  return { done: done.length, doing: doing.length, wish: wish.length, avg }
})

const filteredMedia = computed(() =>
  props.mediaItems.filter((m) => {
    const typeOk = mediaTypeFilter.value === 'ALL' || m.mediaType === mediaTypeFilter.value
    const statusOk = mediaStatusFilter.value === 'ALL' || m.status === mediaStatusFilter.value
    return typeOk && statusOk
  })
)

const showMediaModal = ref(false)
const editingMediaId = ref(null)
const uploadingCover = ref(false)
const mediaForm = ref({
  mediaType: 'BOOK',
  title: '',
  creator: '',
  status: 'WISH',
  rating: 0,
  tags: '',
  finishDate: '',
  coverUrl: '',
  comment: '',
})

function openCreateMedia() {
  editingMediaId.value = null
  mediaForm.value = {
    mediaType: 'BOOK',
    title: '',
    creator: '',
    status: 'DOING',
    rating: 0,
    tags: '',
    finishDate: '',
    coverUrl: '',
    comment: '',
  }
  showMediaModal.value = true
}

function openEditMedia(item) {
  editingMediaId.value = item.id
  mediaForm.value = {
    mediaType: item.mediaType || 'BOOK',
    title: item.title || '',
    creator: item.creator || '',
    status: item.status || 'WISH',
    rating: item.rating || 0,
    tags: item.tags || '',
    finishDate: item.finishDate || '',
    coverUrl: item.coverUrl || '',
    comment: item.comment || '',
  }
  showMediaModal.value = true
}

async function handleCoverUpload(e) {
  const file = e.target.files?.[0]
  if (!file) return
  uploadingCover.value = true
  try {
    const res = await api.uploadFile(file)
    mediaForm.value.coverUrl = res.url
    message.success('封面上传成功')
  } catch (err) {
    message.error(err.message || '封面上传失败')
  } finally {
    uploadingCover.value = false
    e.target.value = ''
  }
}

function submitMedia() {
  if (!mediaForm.value.title.trim()) return
  const payload = {
    mediaType: mediaForm.value.mediaType,
    title: mediaForm.value.title.trim(),
    creator: mediaForm.value.creator.trim(),
    status: mediaForm.value.status,
    rating: Number(mediaForm.value.rating) || 0,
    tags: mediaForm.value.tags.trim(),
    finishDate: mediaForm.value.finishDate || null,
    coverUrl: mediaForm.value.coverUrl.trim(),
    comment: mediaForm.value.comment.trim(),
  }
  if (editingMediaId.value) {
    emit('update-media', { id: editingMediaId.value, ...payload })
  } else {
    emit('create-media', payload)
  }
  showMediaModal.value = false
}

// ==================== Tab 3: Travel Trips (旅行足迹与计划) ====================
const tripStatusFilter = ref('ALL')
const tripStatusOptions = [
  { value: 'WISH', label: '想去心愿单' },
  { value: 'PLANNED', label: '规划 / 即将出发' },
  { value: 'DONE', label: '已打卡足迹' },
]

function tripStatusLabel(s) {
  return { WISH: '想去', PLANNED: '规划中', DONE: '已打卡' }[s] || s
}

function tripStatusTag(s) {
  return { WISH: 'default', PLANNED: 'info', DONE: 'success' }[s] || 'default'
}

const tripStats = computed(() => ({
  done: props.travelTrips.filter((t) => t.status === 'DONE').length,
  planned: props.travelTrips.filter((t) => t.status === 'PLANNED').length,
  wish: props.travelTrips.filter((t) => t.status === 'WISH').length,
}))

const filteredTrips = computed(() => {
  if (tripStatusFilter.value === 'ALL') return props.travelTrips
  return props.travelTrips.filter((t) => t.status === tripStatusFilter.value)
})

function splitComma(str) {
  if (!str) return []
  return str
    .split(/[,，]/)
    .map((s) => s.trim())
    .filter(Boolean)
}

const showTripModal = ref(false)
const editingTripId = ref(null)
const uploadingPhoto = ref(false)
const tripForm = ref({
  destination: '',
  status: 'PLANNED',
  startDate: '',
  endDate: '',
  budgetAmount: null,
  actualAmount: null,
  companions: '',
  checklist: '',
  highlights: '',
  photos: [],
})

function openCreateTrip() {
  editingTripId.value = null
  tripForm.value = {
    destination: '',
    status: 'PLANNED',
    startDate: '',
    endDate: '',
    budgetAmount: null,
    actualAmount: null,
    companions: '',
    checklist: '',
    highlights: '',
    photos: [],
  }
  showTripModal.value = true
}

function openEditTrip(trip) {
  editingTripId.value = trip.id
  tripForm.value = {
    destination: trip.destination || '',
    status: trip.status || 'WISH',
    startDate: trip.startDate || '',
    endDate: trip.endDate || '',
    budgetAmount: trip.budgetAmount ?? null,
    actualAmount: trip.actualAmount ?? null,
    companions: trip.companions || '',
    checklist: trip.checklist || '',
    highlights: trip.highlights || '',
    photos: splitComma(trip.photoUrls),
  }
  showTripModal.value = true
}

async function handleTripPhotoUpload(e) {
  const file = e.target.files?.[0]
  if (!file) return
  uploadingPhoto.value = true
  try {
    const res = await api.uploadFile(file)
    tripForm.value.photos.push(res.url)
    message.success('旅行照片已上传')
  } catch (err) {
    message.error(err.message || '照片上传失败')
  } finally {
    uploadingPhoto.value = false
    e.target.value = ''
  }
}

function removeTripPhoto(idx) {
  tripForm.value.photos.splice(idx, 1)
}

function submitTrip() {
  if (!tripForm.value.destination.trim()) return
  const payload = {
    destination: tripForm.value.destination.trim(),
    status: tripForm.value.status,
    startDate: tripForm.value.startDate || null,
    endDate: tripForm.value.endDate || null,
    budgetAmount: tripForm.value.budgetAmount != null ? Number(tripForm.value.budgetAmount) : null,
    actualAmount: tripForm.value.actualAmount != null ? Number(tripForm.value.actualAmount) : null,
    companions: tripForm.value.companions.trim(),
    checklist: tripForm.value.checklist.trim(),
    highlights: tripForm.value.highlights.trim(),
    photoUrls: tripForm.value.photos.join(','),
  }
  if (editingTripId.value) {
    emit('update-trip', { id: editingTripId.value, ...payload })
  } else {
    emit('create-trip', payload)
  }
  showTripModal.value = false
}
</script>

<template>
  <div class="section-stack">
    <!-- 顶部域内 3 标签切换 -->
    <div class="flex-between" style="flex-wrap: wrap; gap: 10px">
      <NTabs v-model:value="activeTab" type="segment" size="small" style="width: 440px; max-width: 100%">
        <NTab name="habits">生活节律 ({{ habits.length }})</NTab>
        <NTab name="media">书影音馆 ({{ mediaItems.length }})</NTab>
        <NTab name="trips">旅行足迹 ({{ travelTrips.length }})</NTab>
      </NTabs>

      <div class="flex-row" style="gap: 8px">
        <NButton v-if="activeTab === 'media'" type="primary" size="small" @click="openCreateMedia">
          + 添加书影音
        </NButton>
        <NButton v-if="activeTab === 'trips'" type="primary" size="small" @click="openCreateTrip">
          + 新建旅行计划
        </NButton>
      </div>
    </div>

    <!-- ==================== Tab 1: 生活节律 ==================== -->
    <template v-if="activeTab === 'habits'">
      <div class="grid-3">
        <NCard :bordered="true" content-style="padding: 18px 20px;">
          <div class="muted" style="font-size: 12.5px; margin-bottom: 4px">今日基本盘</div>
          <div class="tnum" style="font-size: 24px; font-weight: 600; color: var(--ok-ink)">
            {{ todayDoneCount }} / {{ habits.length }}
          </div>
          <div class="muted" style="font-size: 12px; margin-top: 4px">稳住作息与水分，为主线保留精力</div>
        </NCard>

        <NCard :bordered="true" content-style="padding: 18px 20px;">
          <div class="muted" style="font-size: 12.5px; margin-bottom: 4px">近 7 天完成率</div>
          <div class="tnum" style="font-size: 24px; font-weight: 600">{{ weeklyRate }}%</div>
          <div class="muted" style="font-size: 12px; margin-top: 4px">累计温和打卡 {{ totalChecks }} 次</div>
        </NCard>

        <NCard :bordered="true" content-style="padding: 18px 20px;">
          <div class="muted" style="font-size: 12.5px; margin-bottom: 4px">基本盘原则</div>
          <div style="font-size: 15px; font-weight: 600; margin-top: 4px">生活是燃料，不是额外 KPI</div>
          <div class="secondary" style="font-size: 12.5px; margin-top: 4px">
            不追求全勤完美，能稳住 60%+ 就足以支撑主线长跑
          </div>
        </NCard>
      </div>

      <NCard :bordered="true" content-style="padding: 20px;">
        <div class="flex-between" style="margin-bottom: 16px">
          <div>
            <h3 style="margin: 0; font-size: 15.5px; font-weight: 600">7 天轻量习惯矩阵</h3>
            <p class="muted" style="margin: 2px 0 0; font-size: 12.5px">点击任意格位切换打卡状态</p>
          </div>

          <div class="flex-row">
            <NInput
              v-model:value="newHabitName"
              size="small"
              maxlength="40"
              placeholder="+ 添加轻量习惯"
              style="width: 190px"
              @keyup.enter="submitHabit"
            />
            <NButton size="small" :disabled="!newHabitName.trim()" @click="submitHabit">添加</NButton>
          </div>
        </div>

        <NEmpty v-if="habits.length === 0" description="还没有习惯项，在右上角添加一个吧" style="padding: 20px 0" />
        <div v-else class="data-table-wrap">
          <table class="data-table">
            <thead>
              <tr>
                <th>习惯项</th>
                <th
                  v-for="(iso, idx) in dates"
                  :key="iso"
                  style="text-align: center"
                  :style="{ color: idx === dates.length - 1 ? 'var(--brand-ink)' : 'var(--ink-3)' }"
                >
                  {{ dayLabel(iso, idx) }}
                </th>
                <th style="text-align: right">本周</th>
                <th style="text-align: right">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="h in habits" :key="h.id">
                <td>
                  <div class="flex-row">
                    <NTag size="small" type="success" :bordered="false">{{ h.tag }}</NTag>
                    <span style="font-weight: 500; font-size: 14px">{{ h.name }}</span>
                  </div>
                </td>
                <td v-for="(done, idx) in h.days" :key="`${h.id}-${idx}`" style="text-align: center">
                  <button
                    type="button"
                    :aria-label="`${h.name} ${dates[idx]} ${done ? '已完成' : '未完成'}`"
                    :style="{
                      width: '28px',
                      height: '28px',
                      borderRadius: '8px',
                      display: 'inline-flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      border: '1px solid ' + (done ? 'var(--ok)' : 'var(--line)'),
                      background: done ? 'var(--ok)' : 'var(--bg-canvas)',
                      color: done ? '#ffffff' : 'var(--ink-3)',
                    }"
                    @click="emit('toggle-habit', { habitId: h.id, date: dates[idx] })"
                  >
                    {{ done ? '✓' : '' }}
                  </button>
                </td>
                <td class="tnum secondary" style="text-align: right; font-weight: 500">
                  {{ h.days.filter(Boolean).length }}/{{ dates.length }}
                </td>
                <td style="text-align: right">
                  <NButton size="tiny" quaternary @click="emit('delete-habit', h.id)">删除</NButton>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </NCard>
    </template>

    <!-- ==================== Tab 2: 书影音馆 ==================== -->
    <template v-else-if="activeTab === 'media'">
      <div class="grid-3">
        <NCard :bordered="true" content-style="padding: 16px 18px;">
          <div class="muted" style="font-size: 12.5px">已看完 / 已读完</div>
          <div class="tnum" style="font-size: 24px; font-weight: 600; color: var(--brand); margin-top: 4px">
            {{ mediaStats.done }} <span class="muted" style="font-size: 13px; font-weight: 400">部</span>
          </div>
        </NCard>
        <NCard :bordered="true" content-style="padding: 16px 18px;">
          <div class="muted" style="font-size: 12.5px">正在看 / 愿望单</div>
          <div class="tnum" style="font-size: 22px; font-weight: 600; margin-top: 5px">
            {{ mediaStats.doing }} <span class="muted" style="font-size: 13px; font-weight: 400">在看 · {{ mediaStats.wish }} 想看</span>
          </div>
        </NCard>
        <NCard :bordered="true" content-style="padding: 16px 18px;">
          <div class="muted" style="font-size: 12.5px">个人平均评分</div>
          <div class="tnum" style="font-size: 24px; font-weight: 600; color: var(--warn-ink); margin-top: 4px">
            ★ {{ mediaStats.avg }}
          </div>
        </NCard>
      </div>

      <div class="flex-between" style="flex-wrap: wrap; gap: 10px">
        <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
          <NTag
            v-for="opt in [{ value: 'ALL', label: '全部类型' }, ...mediaTypeOptions]"
            :key="opt.value"
            checkable
            :checked="mediaTypeFilter === opt.value"
            @update:checked="mediaTypeFilter = opt.value"
          >
            {{ opt.label }}
          </NTag>
        </div>
        <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
          <NTag
            v-for="opt in [{ value: 'ALL', label: '全部状态' }, ...mediaStatusOptions]"
            :key="opt.value"
            checkable
            :checked="mediaStatusFilter === opt.value"
            @update:checked="mediaStatusFilter = opt.value"
          >
            {{ opt.label }}
          </NTag>
        </div>
      </div>

      <NCard v-if="filteredMedia.length === 0">
        <NEmpty description="书影音馆还没有匹配的条目，记录一本好书或一部好电影吧" />
      </NCard>
      <div v-else class="grid-2">
        <NCard v-for="m in filteredMedia" :key="m.id" :bordered="true" content-style="padding: 18px 20px;">
          <div style="display: flex; gap: 14px; align-items: flex-start">
            <img
              v-if="m.coverUrl"
              :src="m.coverUrl"
              :alt="m.title"
              style="width: 58px; height: 80px; object-fit: cover; border-radius: 6px; border: 1px solid var(--line); flex-shrink: 0"
            />
            <div style="flex: 1; min-width: 0">
              <div class="flex-between-start" style="gap: 8px; margin-bottom: 6px">
                <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
                  <NTag size="small" :type="mediaTypeTag(m.mediaType)" :bordered="false">
                    {{ mediaTypeLabel(m.mediaType) }}
                  </NTag>
                  <NTag size="small" :type="mediaStatusTag(m.status)" :bordered="false">
                    {{ mediaStatusLabel(m.status) }}
                  </NTag>
                </div>
                <div class="flex-row" style="gap: 4px; flex-shrink: 0">
                  <NButton size="tiny" @click="openEditMedia(m)">编辑</NButton>
                  <NButton size="tiny" quaternary type="error" @click="emit('delete-media', m.id)">删除</NButton>
                </div>
              </div>

              <div style="font-size: 15.5px; font-weight: 600; margin-bottom: 3px">{{ m.title }}</div>
              <div class="muted tnum" style="font-size: 12.5px; margin-bottom: 8px">
                <span v-if="m.creator">{{ m.creator }}</span>
                <span v-if="m.creator && m.finishDate"> · </span>
                <span v-if="m.finishDate">完成于 {{ m.finishDate }}</span>
              </div>

              <div v-if="m.rating > 0" style="color: var(--warn-ink); font-size: 13px; margin-bottom: 6px; letter-spacing: 1px">
                {{ '★'.repeat(m.rating) }}{{ '☆'.repeat(5 - m.rating) }}
              </div>

              <p v-if="m.comment" class="secondary" style="margin: 0 0 8px; font-size: 13px; line-height: 1.55">
                {{ m.comment }}
              </p>

              <div v-if="splitComma(m.tags).length" class="flex-row" style="gap: 6px; flex-wrap: wrap">
                <NTag v-for="t in splitComma(m.tags)" :key="t" size="tiny" :bordered="false">#{{ t }}</NTag>
              </div>
            </div>
          </div>
        </NCard>
      </div>
    </template>

    <!-- ==================== Tab 3: 旅行足迹与计划 ==================== -->
    <template v-else>
      <div class="grid-3">
        <NCard :bordered="true" content-style="padding: 16px 18px;">
          <div class="muted" style="font-size: 12.5px">已打卡目的地</div>
          <div class="tnum" style="font-size: 24px; font-weight: 600; color: var(--ok-ink); margin-top: 4px">
            {{ tripStats.done }} <span class="muted" style="font-size: 13px; font-weight: 400">次</span>
          </div>
        </NCard>
        <NCard :bordered="true" content-style="padding: 16px 18px;">
          <div class="muted" style="font-size: 12.5px">规划中 / 即将出发</div>
          <div class="tnum" style="font-size: 24px; font-weight: 600; color: var(--brand); margin-top: 4px">
            {{ tripStats.planned }} <span class="muted" style="font-size: 13px; font-weight: 400">趟</span>
          </div>
        </NCard>
        <NCard :bordered="true" content-style="padding: 16px 18px;">
          <div class="muted" style="font-size: 12.5px">心愿单目的地</div>
          <div class="tnum" style="font-size: 24px; font-weight: 600; margin-top: 4px">
            {{ tripStats.wish }} <span class="muted" style="font-size: 13px; font-weight: 400">处</span>
          </div>
        </NCard>
      </div>

      <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
        <NTag
          v-for="opt in [{ value: 'ALL', label: '全部旅行' }, ...tripStatusOptions]"
          :key="opt.value"
          checkable
          :checked="tripStatusFilter === opt.value"
          @update:checked="tripStatusFilter = opt.value"
        >
          {{ opt.label }}
        </NTag>
      </div>

      <NCard v-if="filteredTrips.length === 0">
        <NEmpty description="暂无旅行计划或足迹，记录下想去的地方吧" />
      </NCard>

      <div v-else style="display: flex; flex-direction: column; gap: 12px">
        <NCard v-for="trip in filteredTrips" :key="trip.id" :bordered="true" content-style="padding: 18px 20px;">
          <div class="flex-between-start" style="margin-bottom: 10px">
            <div>
              <div class="flex-row" style="gap: 8px; flex-wrap: wrap; margin-bottom: 4px">
                <NTag size="small" :type="tripStatusTag(trip.status)" :bordered="false">
                  {{ tripStatusLabel(trip.status) }}
                </NTag>
                <span style="font-size: 16px; font-weight: 600">{{ trip.destination }}</span>
                <span v-if="trip.companions" class="muted" style="font-size: 12.5px">· {{ trip.companions }}</span>
              </div>
              <div class="flex-row muted tnum" style="gap: 14px; font-size: 12.5px; flex-wrap: wrap">
                <span v-if="trip.startDate">
                  日期：{{ trip.startDate }}<template v-if="trip.endDate"> ~ {{ trip.endDate }}</template>
                </span>
                <span v-if="trip.budgetAmount != null">预算 ¥{{ trip.budgetAmount }}</span>
                <span v-if="trip.actualAmount != null" style="color: var(--ink-1)">实花 ¥{{ trip.actualAmount }}</span>
              </div>
            </div>

            <div class="flex-row" style="gap: 6px; flex-shrink: 0">
              <NButton size="tiny" @click="openEditTrip(trip)">编辑</NButton>
              <NButton size="tiny" quaternary type="error" @click="emit('delete-trip', trip.id)">删除</NButton>
            </div>
          </div>

          <p v-if="trip.highlights" class="secondary" style="margin: 0 0 10px; font-size: 13.5px; line-height: 1.6">
            {{ trip.highlights }}
          </p>

          <div v-if="splitComma(trip.checklist).length" style="margin-bottom: 10px">
            <div class="muted" style="font-size: 12px; margin-bottom: 6px">行前清单 / 必带项</div>
            <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
              <NTag v-for="c in splitComma(trip.checklist)" :key="c" size="small" :bordered="false">{{ c }}</NTag>
            </div>
          </div>

          <div
            v-if="splitComma(trip.photoUrls).length"
            style="display: flex; gap: 10px; flex-wrap: wrap; padding-top: 10px; border-top: 1px solid var(--line)"
          >
            <a
              v-for="(url, idx) in splitComma(trip.photoUrls)"
              :key="idx"
              :href="url"
              target="_blank"
              rel="noopener noreferrer"
            >
              <img
                :src="url"
                alt="旅行照片"
                style="width: 72px; height: 72px; object-fit: cover; border-radius: 8px; border: 1px solid var(--line)"
              />
            </a>
          </div>
        </NCard>
      </div>
    </template>

    <!-- 弹窗 1：新增 / 编辑书影音 -->
    <NModal
      v-model:show="showMediaModal"
      preset="card"
      :title="editingMediaId ? '编辑书影音记录' : '添加到书影音馆'"
      style="width: min(560px, 94vw)"
    >
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div class="grid-2">
          <div>
            <label class="field-label">作品类型</label>
            <NSelect v-model:value="mediaForm.mediaType" :options="mediaTypeOptions" />
          </div>
          <div>
            <label class="field-label">当前状态</label>
            <NSelect v-model:value="mediaForm.status" :options="mediaStatusOptions" />
          </div>
        </div>

        <div class="grid-2">
          <div>
            <label class="field-label">作品名称 *</label>
            <NInput v-model:value="mediaForm.title" placeholder="书名 / 影片名 / 播客单集" />
          </div>
          <div>
            <label class="field-label">作者 / 导演 / 主播</label>
            <NInput v-model:value="mediaForm.creator" placeholder="可选" />
          </div>
        </div>

        <div class="grid-2">
          <div>
            <label class="field-label">个人评分</label>
            <NRate v-model:value="mediaForm.rating" clearable />
          </div>
          <div>
            <label class="field-label">完成日期（可选）</label>
            <input v-model="mediaForm.finishDate" type="date" class="field" />
          </div>
        </div>

        <div class="grid-2">
          <div>
            <label class="field-label">标签（逗号分隔）</label>
            <NInput v-model:value="mediaForm.tags" placeholder="例如：科幻,思考,年度最爱" />
          </div>
          <div>
            <label class="field-label">封面图（可选）</label>
            <div class="flex-row" style="gap: 8px">
              <label class="panel-soft" style="padding: 6px 10px; cursor: pointer; font-size: 12.5px">
                {{ uploadingCover ? '上传中...' : '+ 上传封面' }}
                <input type="file" accept=".png,.jpg,.jpeg,.webp" style="display: none" @change="handleCoverUpload" />
              </label>
              <NTag v-if="mediaForm.coverUrl" size="small" closable @close="mediaForm.coverUrl = ''">已选封面</NTag>
            </div>
          </div>
        </div>

        <div>
          <label class="field-label">一句话短评 / 摘录</label>
          <NInput v-model:value="mediaForm.comment" type="textarea" :rows="3" placeholder="留下一句最打动你的台词、观点或感受..." />
        </div>

        <div class="modal-actions">
          <NButton @click="showMediaModal = false">取消</NButton>
          <NButton type="primary" :disabled="!mediaForm.title.trim()" @click="submitMedia">保存记录</NButton>
        </div>
      </div>
    </NModal>

    <!-- 弹窗 2：新增 / 编辑旅行计划 -->
    <NModal
      v-model:show="showTripModal"
      preset="card"
      :title="editingTripId ? '编辑旅行记录' : '新建旅行计划 / 足迹'"
      style="width: min(600px, 95vw)"
    >
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div class="grid-2">
          <div>
            <label class="field-label">目的地 *</label>
            <NInput v-model:value="tripForm.destination" placeholder="例如：日本京都 / 川西小环线" />
          </div>
          <div>
            <label class="field-label">状态</label>
            <NSelect v-model:value="tripForm.status" :options="tripStatusOptions" />
          </div>
        </div>

        <div class="grid-2">
          <div>
            <label class="field-label">出发日期</label>
            <input v-model="tripForm.startDate" type="date" class="field" />
          </div>
          <div>
            <label class="field-label">返程日期</label>
            <input v-model="tripForm.endDate" type="date" class="field" />
          </div>
        </div>

        <div class="grid-3">
          <div>
            <label class="field-label">预算 (元)</label>
            <NInputNumber v-model:value="tripForm.budgetAmount" :min="0" :step="500" style="width: 100%" />
          </div>
          <div>
            <label class="field-label">实际花费 (元)</label>
            <NInputNumber v-model:value="tripForm.actualAmount" :min="0" :step="500" style="width: 100%" />
          </div>
          <div>
            <label class="field-label">同行人</label>
            <NInput v-model:value="tripForm.companions" placeholder="独行 / 家人 / 好友" />
          </div>
        </div>

        <div>
          <label class="field-label">行前清单（逗号分隔）</label>
          <NInput v-model:value="tripForm.checklist" placeholder="例如：护照,防晒霜,充电宝,机票酒店确认单" />
        </div>

        <div>
          <label class="field-label">行程亮点 / 旅途回忆</label>
          <NInput v-model:value="tripForm.highlights" type="textarea" :rows="3" placeholder="最值得去的路线、美食或难忘瞬间..." />
        </div>

        <div>
          <label class="field-label">旅途精选照片（可选）</label>
          <div class="flex-row" style="gap: 8px; flex-wrap: wrap">
            <label class="panel-soft" style="padding: 6px 12px; cursor: pointer; font-size: 12.5px">
              {{ uploadingPhoto ? '上传中...' : '+ 上传旅行照片' }}
              <input type="file" accept=".png,.jpg,.jpeg,.webp" style="display: none" @change="handleTripPhotoUpload" />
            </label>
            <NTag
              v-for="(url, idx) in tripForm.photos"
              :key="idx"
              size="small"
              closable
              @close="removeTripPhoto(idx)"
            >
              照片 {{ idx + 1 }}
            </NTag>
          </div>
        </div>

        <div class="modal-actions">
          <NButton @click="showTripModal = false">取消</NButton>
          <NButton type="primary" :disabled="!tripForm.destination.trim()" @click="submitTrip">保存旅行</NButton>
        </div>
      </div>
    </NModal>
  </div>
</template>
