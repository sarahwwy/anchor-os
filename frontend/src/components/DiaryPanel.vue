<script setup>
import { onMounted, ref } from 'vue'
import { NButton, NCard, NEmpty, NImage, NImageGroup, NInput, NModal, NPopconfirm, NTag, useMessage } from 'naive-ui'
import { api } from '../api/client'
import { stageBApi } from '../api/stageB'

const message = useMessage()
const diaries = ref([])
const showModal = ref(false)
const editingId = ref(null)
const uploading = ref(false)
const form = ref({
  diaryDate: new Date().toISOString().slice(0, 10),
  title: '',
  content: '',
  mood: '平静',
  weather: '晴',
  images: [],
})

const moods = ['开心', '平静', '充实', '治愈', '疲惫', '焦虑']
const weathers = ['晴', '多云', '阴', '小雨', '雪']

async function load() {
  try {
    diaries.value = await stageBApi.listDiaries()
  } catch (err) {
    message.error(err.message)
  }
}

function splitImages(raw) {
  return String(raw || '').split(',').map((s) => s.trim()).filter(Boolean)
}

function openCreate() {
  editingId.value = null
  form.value = {
    diaryDate: new Date().toISOString().slice(0, 10),
    title: '',
    content: '',
    mood: '平静',
    weather: '晴',
    images: [],
  }
  showModal.value = true
}

function openEdit(d) {
  editingId.value = d.id
  form.value = {
    diaryDate: d.diaryDate || new Date().toISOString().slice(0, 10),
    title: d.title,
    content: d.content,
    mood: d.mood || '平静',
    weather: d.weather || '晴',
    images: splitImages(d.imageUrls),
  }
  showModal.value = true
}

async function onUpload(e) {
  const file = e.target.files?.[0]
  if (!file) return
  uploading.value = true
  try {
    const res = await api.uploadFile(file)
    form.value.images.push(res.url)
    message.success('图片已上传')
  } catch (err) {
    message.error(err.message || '图片上传失败')
  } finally {
    uploading.value = false
    e.target.value = ''
  }
}

async function saveDiary() {
  if (!form.value.title.trim() || !form.value.content.trim()) {
    message.warning('请填写日记标题和内容')
    return
  }
  const payload = {
    diaryDate: form.value.diaryDate,
    title: form.value.title.trim(),
    content: form.value.content.trim(),
    mood: form.value.mood,
    weather: form.value.weather,
    imageUrls: form.value.images.join(','),
  }
  try {
    if (editingId.value) {
      await stageBApi.updateDiary(editingId.value, payload)
      message.success('日记已更新')
    } else {
      await stageBApi.createDiary(payload)
      message.success('日记已保存 ✓')
    }
    showModal.value = false
    await load()
  } catch (err) {
    message.error(err.message)
  }
}

async function deleteDiary(id) {
  try {
    await stageBApi.deleteDiary(id)
    message.success('已删除日记')
    await load()
  } catch (err) {
    message.error(err.message)
  }
}

onMounted(load)
</script>

<template>
  <div style="display: flex; flex-direction: column; gap: 14px">
    <div class="flex-between">
      <div>
        <strong style="font-size: 15.5px">📔 随手图文日记</strong>
        <span class="muted" style="font-size: 12.5px; margin-left: 8px">记录生活点滴与闪光瞬间</span>
      </div>
      <NButton type="primary" size="small" @click="openCreate">+ 写日记</NButton>
    </div>

    <NCard v-if="diaries.length === 0">
      <NEmpty description="还没有写过日记，点右上角记录今天的一件小事吧" />
    </NCard>

    <div v-else style="display: flex; flex-direction: column; gap: 12px">
      <NCard v-for="d in diaries" :key="d.id" :bordered="true" content-style="padding: 18px 20px;">
        <div class="flex-between-start" style="gap: 10px; margin-bottom: 8px">
          <div>
            <div class="flex-row" style="gap: 8px; flex-wrap: wrap; margin-bottom: 4px">
              <span class="tnum" style="font-size: 12.5px; font-weight: 600; color: var(--brand)">{{ d.diaryDate }}</span>
              <NTag v-if="d.mood" size="tiny" type="info" :bordered="false">{{ d.mood }}</NTag>
              <NTag v-if="d.weather" size="tiny" :bordered="false">{{ d.weather }}</NTag>
            </div>
            <strong style="font-size: 16px">{{ d.title }}</strong>
          </div>
          <div class="flex-row" style="gap: 4px; flex-shrink: 0">
            <NButton size="tiny" quaternary @click="openEdit(d)">编辑</NButton>
            <NPopconfirm @positive-click="deleteDiary(d.id)">
              <template #trigger>
                <NButton size="tiny" quaternary type="error">删除</NButton>
              </template>
              确认删除这篇日记？
            </NPopconfirm>
          </div>
        </div>
        <p style="margin: 0; font-size: 14px; line-height: 1.7; white-space: pre-wrap">{{ d.content }}</p>

        <div v-if="splitImages(d.imageUrls).length" style="margin-top: 12px">
          <NImageGroup>
            <div class="flex-row" style="gap: 8px; flex-wrap: wrap">
              <NImage
                v-for="(url, idx) in splitImages(d.imageUrls)"
                :key="idx"
                :src="url"
                width="88"
                height="88"
                object-fit="cover"
                style="border-radius: 10px; border: 1px solid var(--line)"
              />
            </div>
          </NImageGroup>
        </div>
      </NCard>
    </div>

    <NModal v-model:show="showModal" preset="card" :title="editingId ? '编辑日记' : '写一篇日记'" style="width: min(540px, 94vw)">
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div class="grid-2">
          <div>
            <label class="field-label">日期</label>
            <input v-model="form.diaryDate" type="date" class="field" />
          </div>
          <div>
            <label class="field-label">标题 *</label>
            <NInput v-model:value="form.title" placeholder="给今天起个小标题" />
          </div>
        </div>
        <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
          <span class="muted" style="font-size: 12px">心情：</span>
          <NTag v-for="m in moods" :key="m" size="small" checkable :checked="form.mood === m" @update:checked="form.mood = m">{{ m }}</NTag>
        </div>
        <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
          <span class="muted" style="font-size: 12px">天气：</span>
          <NTag v-for="w in weathers" :key="w" size="small" checkable :checked="form.weather === w" @update:checked="form.weather = w">{{ w }}</NTag>
        </div>
        <div>
          <label class="field-label">正文 *</label>
          <NInput v-model:value="form.content" type="textarea" :rows="5" placeholder="记录今天发生的事、感受或小确幸..." />
        </div>
        <div>
          <label class="field-label">配图（可选）</label>
          <div class="flex-row" style="gap: 8px; flex-wrap: wrap">
            <label class="panel-soft" style="padding: 6px 12px; cursor: pointer; font-size: 12.5px">
              {{ uploading ? '上传中...' : '+ 添加照片' }}
              <input type="file" accept="image/*" style="display: none" :disabled="uploading" @change="onUpload" />
            </label>
            <NTag
              v-for="(u, i) in form.images"
              :key="i"
              size="small"
              closable
              @close="form.images.splice(i, 1)"
            >
              照片 {{ i + 1 }}
            </NTag>
          </div>
        </div>
        <div class="modal-actions">
          <NButton @click="showModal = false">取消</NButton>
          <NButton type="primary" @click="saveDiary">保存日记</NButton>
        </div>
      </div>
    </NModal>
  </div>
</template>
