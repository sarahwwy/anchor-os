<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import {
  NButton,
  NCard,
  NCheckbox,
  NEmpty,
  NInput,
  NModal,
  NSelect,
  NSwitch,
  NTag,
  useMessage,
} from 'naive-ui'
import { authApi } from '../../api/auth'
import { adminApi } from '../../api/admin'

const props = defineProps({
  page: { type: String, required: true }, // 'users' | 'announcements' | 'feedbacks' | 'logs'
})

const message = useMessage()
const loading = ref(false)

// ==================== 1. 账号管理 ====================
const users = ref([])
const userKeyword = ref('')
const userRoleFilter = ref('ALL')
const showUserModal = ref(false)
const editingUser = ref(null)
const userForm = ref({ username: '', displayName: '', password: '', role: 'USER', enabled: true })

const roleOptions = [
  { value: 'USER', label: '普通用户' },
  { value: 'ADMIN', label: '管理员' },
]

const filteredUsers = computed(() =>
  users.value.filter((u) => {
    const kw = userKeyword.value.trim().toLowerCase()
    const matchKw = !kw || u.username.toLowerCase().includes(kw) || (u.displayName || '').toLowerCase().includes(kw)
    const matchRole = userRoleFilter.value === 'ALL' || u.role === userRoleFilter.value
    return matchKw && matchRole
  })
)

async function loadUsers() {
  loading.value = true
  try {
    users.value = await authApi.listUsers()
  } catch (err) {
    message.error(err.message)
  } finally {
    loading.value = false
  }
}

function openCreateUser() {
  editingUser.value = null
  userForm.value = { username: '', displayName: '', password: '', role: 'USER', enabled: true }
  showUserModal.value = true
}

function openEditUser(u) {
  editingUser.value = u
  userForm.value = { username: u.username, displayName: u.displayName, password: '', role: u.role, enabled: u.enabled }
  showUserModal.value = true
}

async function saveUser() {
  try {
    if (editingUser.value) {
      await authApi.updateUser(editingUser.value.id, {
        displayName: userForm.value.displayName,
        role: userForm.value.role,
        enabled: userForm.value.enabled,
        resetPassword: userForm.value.password || undefined,
      })
      message.success('用户信息已更新')
    } else {
      await authApi.createUser({
        username: userForm.value.username,
        displayName: userForm.value.displayName,
        password: userForm.value.password,
        role: userForm.value.role,
      })
      message.success('新用户已创建')
    }
    showUserModal.value = false
    await loadUsers()
  } catch (err) {
    message.error(err.message)
  }
}

async function quickToggleUser(u, val) {
  try {
    await authApi.updateUser(u.id, { enabled: val })
    u.enabled = val
    message.success(val ? `已启用 ${u.username}` : `已停用 ${u.username}`)
  } catch (err) {
    message.error(err.message)
    await loadUsers()
  }
}

// ==================== 2. 系统公告 ====================
const announcements = ref([])
const annKeyword = ref('')
const annStatus = ref('ALL')
const showAnnModal = ref(false)
const editingAnnId = ref(null)
const annForm = ref({ title: '', content: '', level: 'INFO', status: 'PUBLISHED', pinned: false })

async function loadAnnouncements() {
  loading.value = true
  try {
    announcements.value = await adminApi.listAnnouncements({ keyword: annKeyword.value, status: annStatus.value })
  } catch (err) {
    message.error(err.message)
  } finally {
    loading.value = false
  }
}

function openCreateAnn() {
  editingAnnId.value = null
  annForm.value = { title: '', content: '', level: 'INFO', status: 'PUBLISHED', pinned: false }
  showAnnModal.value = true
}

function openEditAnn(a) {
  editingAnnId.value = a.id
  annForm.value = {
    title: a.title,
    content: a.content,
    level: a.level || 'INFO',
    status: a.status || 'PUBLISHED',
    pinned: !!a.pinned,
  }
  showAnnModal.value = true
}

async function saveAnn() {
  try {
    if (editingAnnId.value) {
      await adminApi.updateAnnouncement(editingAnnId.value, annForm.value)
      message.success('系统公告已更新')
    } else {
      await adminApi.createAnnouncement(annForm.value)
      message.success('系统公告已发布')
    }
    showAnnModal.value = false
    await loadAnnouncements()
  } catch (err) {
    message.error(err.message)
  }
}

async function removeAnn(id) {
  try {
    await adminApi.deleteAnnouncement(id)
    message.success('公告已删除')
    await loadAnnouncements()
  } catch (err) {
    message.error(err.message)
  }
}

// ==================== 3. 意见反馈 ====================
const feedbacks = ref([])
const fbUsername = ref('')
const fbStatus = ref('ALL')
const selectedFbIds = ref([])
const showFbDetailModal = ref(false)
const activeFb = ref(null)
const fbReplyDraft = ref('')

async function loadFeedbacks() {
  loading.value = true
  try {
    feedbacks.value = await adminApi.listFeedbacks({ username: fbUsername.value, status: fbStatus.value })
    selectedFbIds.value = []
  } catch (err) {
    message.error(err.message)
  } finally {
    loading.value = false
  }
}

function openFbModal(fb) {
  activeFb.value = fb
  fbReplyDraft.value = fb.replyContent || ''
  showFbDetailModal.value = true
}

async function submitFbReply() {
  if (!activeFb.value || !fbReplyDraft.value.trim()) {
    message.warning('请输入回复内容')
    return
  }
  try {
    await adminApi.replyFeedback(activeFb.value.id, { replyContent: fbReplyDraft.value.trim(), status: 'RESOLVED' })
    message.success('已回复并标记为已处理')
    showFbDetailModal.value = false
    await loadFeedbacks()
  } catch (err) {
    message.error(err.message)
  }
}

async function deleteOneFb(id) {
  try {
    await adminApi.deleteFeedback(id)
    message.success('已删除该条反馈')
    await loadFeedbacks()
  } catch (err) {
    message.error(err.message)
  }
}

async function batchDeleteFb() {
  if (!selectedFbIds.value.length) return
  try {
    await adminApi.batchDeleteFeedbacks(selectedFbIds.value)
    message.success(`已批量删除 ${selectedFbIds.value.length} 条反馈`)
    await loadFeedbacks()
  } catch (err) {
    message.error(err.message)
  }
}

function toggleFbCheck(id, checked) {
  if (checked) {
    if (!selectedFbIds.value.includes(id)) selectedFbIds.value.push(id)
  } else {
    selectedFbIds.value = selectedFbIds.value.filter((x) => x !== id)
  }
}

// ==================== 4. 操作日志 ====================
const opLogs = ref([])
const logModule = ref('ALL')
const logUsername = ref('')
const logKeyword = ref('')

const moduleFilterOptions = [
  { value: 'ALL', label: '全部模块' },
  { value: '账号管理', label: '账号管理' },
  { value: '系统公告', label: '系统公告' },
  { value: '意见反馈', label: '意见反馈' },
  { value: '健康记录', label: '健康记录' },
  { value: '收支记录', label: '收支记录' },
  { value: '习惯打卡', label: '习惯打卡' },
  { value: '习惯模板', label: '习惯模板' },
  { value: '目标管理', label: '目标管理' },
  { value: '联动规则', label: '联动规则' },
  { value: '番茄钟', label: '番茄钟' },
  { value: '日记', label: '日记' },
  { value: '物品清单', label: '物品清单' },
  { value: '借还记录', label: '借还记录' },
  { value: '备忘录', label: '备忘录' },
]

async function loadLogs() {
  loading.value = true
  try {
    opLogs.value = await adminApi.listOperationLogs({
      module: logModule.value,
      username: logUsername.value,
      keyword: logKeyword.value,
      limit: 150,
    })
  } catch (err) {
    message.error(err.message)
  } finally {
    loading.value = false
  }
}

function fmtTime(iso) {
  if (!iso) return '-'
  return String(iso).replace('T', ' ').slice(0, 19)
}

async function loadCurrent() {
  if (props.page === 'users') await loadUsers()
  else if (props.page === 'announcements') await loadAnnouncements()
  else if (props.page === 'feedbacks') await loadFeedbacks()
  else if (props.page === 'logs') await loadLogs()
}

watch(() => props.page, loadCurrent)
onMounted(loadCurrent)
</script>

<template>
  <!-- 1. 账号管理 -->
  <NCard v-if="page === 'users'" :bordered="true" content-style="padding: 20px;">
    <div class="admin-toolbar">
      <h3 class="admin-page-title">账号管理</h3>
      <div class="admin-toolbar-right">
        <NInput v-model:value="userKeyword" size="small" placeholder="搜索账号或昵称..." style="width: 200px" clearable />
        <NSelect
          v-model:value="userRoleFilter"
          size="small"
          style="width: 120px"
          :options="[{ value: 'ALL', label: '全部角色' }, ...roleOptions]"
        />
        <NButton size="small" type="info" @click="openCreateUser">+ 新增账号</NButton>
      </div>
    </div>

    <div class="admin-table-wrap">
      <table class="admin-table">
        <thead>
          <tr>
            <th>ID</th>
            <th>账号</th>
            <th>昵称</th>
            <th>角色</th>
            <th>状态</th>
            <th>创建时间</th>
            <th style="text-align: right">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="u in filteredUsers" :key="u.id">
            <td class="tnum muted">#{{ u.id }}</td>
            <td><strong>{{ u.username }}</strong></td>
            <td>{{ u.displayName }}</td>
            <td>
              <NTag size="small" :type="u.role === 'ADMIN' ? 'warning' : 'info'" :bordered="false">
                {{ u.role === 'ADMIN' ? '管理员' : '普通用户' }}
              </NTag>
            </td>
            <td>
              <NSwitch :value="u.enabled" size="small" @update:value="(v) => quickToggleUser(u, v)" />
            </td>
            <td class="tnum muted">{{ fmtTime(u.createdAt) }}</td>
            <td style="text-align: right">
              <NButton size="tiny" quaternary type="info" @click="openEditUser(u)">编辑 / 重置密码</NButton>
            </td>
          </tr>
        </tbody>
      </table>
      <NEmpty v-if="!loading && filteredUsers.length === 0" description="暂无匹配用户" style="padding: 36px 0" />
    </div>

    <NModal v-model:show="showUserModal" preset="card" :title="editingUser ? '编辑用户' : '新增用户'" style="width: 440px">
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div>
          <label class="field-label">用户名 *</label>
          <NInput v-model:value="userForm.username" :disabled="!!editingUser" placeholder="3~32位字母/数字" />
        </div>
        <div>
          <label class="field-label">显示昵称</label>
          <NInput v-model:value="userForm.displayName" placeholder="例如：张三" />
        </div>
        <div>
          <label class="field-label">{{ editingUser ? '重置密码（留空不修改）' : '初始密码（≥6位）*' }}</label>
          <NInput v-model:value="userForm.password" type="password" show-password-on="click" />
        </div>
        <div>
          <label class="field-label">角色权限</label>
          <NSelect v-model:value="userForm.role" :options="roleOptions" />
        </div>
        <div class="flex-row" style="justify-content: flex-end; gap: 8px; margin-top: 6px">
          <NButton @click="showUserModal = false">取消</NButton>
          <NButton type="info" @click="saveUser">保存</NButton>
        </div>
      </div>
    </NModal>
  </NCard>

  <!-- 2. 系统公告 -->
  <NCard v-else-if="page === 'announcements'" :bordered="true" content-style="padding: 20px;">
    <div class="admin-toolbar">
      <h3 class="admin-page-title">系统公告</h3>
      <div class="admin-toolbar-right">
        <NInput
          v-model:value="annKeyword"
          size="small"
          placeholder="搜索公告标题或内容..."
          style="width: 210px"
          clearable
          @keyup.enter="loadAnnouncements"
        />
        <NSelect
          v-model:value="annStatus"
          size="small"
          style="width: 120px"
          :options="[
            { value: 'ALL', label: '全部状态' },
            { value: 'PUBLISHED', label: '已发布' },
            { value: 'DRAFT', label: '草稿' },
          ]"
          @update:value="loadAnnouncements"
        />
        <NButton size="small" @click="loadAnnouncements">查询</NButton>
        <NButton size="small" type="info" @click="openCreateAnn">+ 发布公告</NButton>
      </div>
    </div>

    <div class="admin-table-wrap">
      <table class="admin-table">
        <thead>
          <tr>
            <th>标题</th>
            <th>级别</th>
            <th>状态</th>
            <th>发布人</th>
            <th>发布时间</th>
            <th style="text-align: right">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="a in announcements" :key="a.id">
            <td>
              <div class="flex-row" style="gap: 6px">
                <NTag v-if="a.pinned" size="tiny" type="warning" :bordered="false">置顶</NTag>
                <strong>{{ a.title }}</strong>
              </div>
              <div class="muted" style="font-size: 12px; margin-top: 2px; max-width: 440px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap">
                {{ a.content }}
              </div>
            </td>
            <td>
              <NTag
                size="small"
                :type="a.level === 'IMPORTANT' ? 'error' : a.level === 'MAINTENANCE' ? 'warning' : 'info'"
                :bordered="false"
              >
                {{ a.level === 'IMPORTANT' ? '重要' : a.level === 'MAINTENANCE' ? '维护' : '常规' }}
              </NTag>
            </td>
            <td>
              <NTag size="small" :type="a.status === 'PUBLISHED' ? 'success' : 'default'" :bordered="false">
                {{ a.status === 'PUBLISHED' ? '已发布' : '草稿' }}
              </NTag>
            </td>
            <td class="muted">{{ a.authorName || '管理员' }}</td>
            <td class="tnum muted">{{ fmtTime(a.publishedAt || a.createdAt) }}</td>
            <td style="text-align: right; white-space: nowrap">
              <NButton size="tiny" quaternary type="info" @click="openEditAnn(a)">修改</NButton>
              <NButton size="tiny" quaternary type="error" @click="removeAnn(a.id)">删除</NButton>
            </td>
          </tr>
        </tbody>
      </table>
      <NEmpty v-if="!loading && announcements.length === 0" description="暂无系统公告" style="padding: 36px 0" />
    </div>

    <NModal v-model:show="showAnnModal" preset="card" :title="editingAnnId ? '编辑公告' : '发布系统公告'" style="width: 520px">
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div>
          <label class="field-label">公告标题 *</label>
          <NInput v-model:value="annForm.title" placeholder="请输入公告标题" />
        </div>
        <div class="grid-2" style="gap: 10px">
          <div>
            <label class="field-label">公告级别</label>
            <NSelect
              v-model:value="annForm.level"
              :options="[
                { value: 'INFO', label: '常规通知' },
                { value: 'IMPORTANT', label: '重要公告' },
                { value: 'MAINTENANCE', label: '系统维护' },
              ]"
            />
          </div>
          <div>
            <label class="field-label">发布状态</label>
            <NSelect
              v-model:value="annForm.status"
              :options="[
                { value: 'PUBLISHED', label: '立即发布' },
                { value: 'DRAFT', label: '存为草稿' },
              ]"
            />
          </div>
        </div>
        <div class="flex-row" style="gap: 8px">
          <NSwitch v-model:value="annForm.pinned" />
          <span style="font-size: 13px">置顶展示</span>
        </div>
        <div>
          <label class="field-label">公告正文 *</label>
          <NInput v-model:value="annForm.content" type="textarea" :rows="4" placeholder="输入公告详细内容..." />
        </div>
        <div class="flex-row" style="justify-content: flex-end; gap: 8px">
          <NButton @click="showAnnModal = false">取消</NButton>
          <NButton type="info" @click="saveAnn">保存</NButton>
        </div>
      </div>
    </NModal>
  </NCard>

  <!-- 3. 意见反馈 -->
  <NCard v-else-if="page === 'feedbacks'" :bordered="true" content-style="padding: 20px;">
    <div class="admin-toolbar">
      <h3 class="admin-page-title">意见反馈</h3>
      <div class="admin-toolbar-right">
        <NInput
          v-model:value="fbUsername"
          size="small"
          placeholder="全部用户（输入账号筛选）"
          style="width: 190px"
          clearable
          @keyup.enter="loadFeedbacks"
        />
        <NSelect
          v-model:value="fbStatus"
          size="small"
          style="width: 120px"
          :options="[
            { value: 'ALL', label: '处理状态' },
            { value: 'PENDING', label: '待处理' },
            { value: 'RESOLVED', label: '已处理' },
          ]"
          @update:value="loadFeedbacks"
        />
        <NButton size="small" @click="loadFeedbacks">筛选</NButton>
        <NButton size="small" type="error" secondary :disabled="selectedFbIds.length === 0" @click="batchDeleteFb">
          批量删除 ({{ selectedFbIds.length }})
        </NButton>
      </div>
    </div>

    <div class="admin-table-wrap">
      <table class="admin-table">
        <thead>
          <tr>
            <th style="width: 36px"></th>
            <th>账号</th>
            <th>反馈内容</th>
            <th>回复内容</th>
            <th>回复时间</th>
            <th>处理状态</th>
            <th style="text-align: right">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="fb in feedbacks" :key="fb.id">
            <td>
              <NCheckbox
                :checked="selectedFbIds.includes(fb.id)"
                @update:checked="(v) => toggleFbCheck(fb.id, v)"
              />
            </td>
            <td><strong>{{ fb.username }}</strong></td>
            <td>
              <NButton text type="info" size="small" @click="openFbModal(fb)">
                👁 查看详情
              </NButton>
              <div class="muted" style="font-size: 12px; max-width: 240px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap">
                {{ fb.content }}
              </div>
            </td>
            <td>
              <template v-if="fb.replyContent">
                <NButton text type="info" size="small" @click="openFbModal(fb)">👁 查看回复</NButton>
              </template>
              <span v-else class="muted">暂未回复</span>
            </td>
            <td class="tnum muted">{{ fmtTime(fb.repliedAt || fb.createdAt) }}</td>
            <td>
              <NTag size="small" :type="fb.status === 'RESOLVED' ? 'success' : 'warning'" :bordered="false">
                {{ fb.status === 'RESOLVED' ? '已处理' : '待处理' }}
              </NTag>
            </td>
            <td style="text-align: right; white-space: nowrap">
              <NButton size="tiny" quaternary type="info" @click="openFbModal(fb)">
                {{ fb.status === 'RESOLVED' ? '修改回复' : '去回复' }}
              </NButton>
              <NButton size="tiny" quaternary type="error" @click="deleteOneFb(fb.id)">删除</NButton>
            </td>
          </tr>
        </tbody>
      </table>
      <NEmpty v-if="!loading && feedbacks.length === 0" description="暂无用户意见反馈" style="padding: 36px 0" />
    </div>

    <NModal v-model:show="showFbDetailModal" preset="card" title="意见反馈详情与回复" style="width: 520px">
      <div v-if="activeFb" style="display: flex; flex-direction: column; gap: 14px">
        <div class="panel-soft" style="padding: 12px 14px">
          <div class="flex-between" style="margin-bottom: 6px; font-size: 12.5px">
            <span><strong>{{ activeFb.username }}</strong> 提交于 {{ fmtTime(activeFb.createdAt) }}</span>
            <NTag size="tiny" :type="activeFb.status === 'RESOLVED' ? 'success' : 'warning'" :bordered="false">
              {{ activeFb.status === 'RESOLVED' ? '已处理' : '待处理' }}
            </NTag>
          </div>
          <div style="font-size: 14px; line-height: 1.6; white-space: pre-wrap">{{ activeFb.content }}</div>
        </div>
        <div>
          <label class="field-label">管理员回复内容 *</label>
          <NInput v-model:value="fbReplyDraft" type="textarea" :rows="4" placeholder="填写处理结果与答复..." />
        </div>
        <div class="flex-row" style="justify-content: flex-end; gap: 8px">
          <NButton @click="showFbDetailModal = false">取消</NButton>
          <NButton type="info" @click="submitFbReply">提交回复并标记已处理</NButton>
        </div>
      </div>
    </NModal>
  </NCard>

  <!-- 4. 操作日志 -->
  <NCard v-else :bordered="true" content-style="padding: 20px;">
    <div class="admin-toolbar">
      <h3 class="admin-page-title">操作日志</h3>
      <div class="admin-toolbar-right">
        <NSelect
          v-model:value="logModule"
          size="small"
          style="width: 130px"
          :options="moduleFilterOptions"
          @update:value="loadLogs"
        />
        <NInput
          v-model:value="logUsername"
          size="small"
          placeholder="操作账号..."
          style="width: 140px"
          clearable
          @keyup.enter="loadLogs"
        />
        <NInput
          v-model:value="logKeyword"
          size="small"
          placeholder="路径或操作关键词..."
          style="width: 170px"
          clearable
          @keyup.enter="loadLogs"
        />
        <NButton size="small" type="info" @click="loadLogs">查询</NButton>
      </div>
    </div>

    <div class="admin-table-wrap">
      <table class="admin-table">
        <thead>
          <tr>
            <th>时间</th>
            <th>账号</th>
            <th>所属模块</th>
            <th>操作行为</th>
            <th>请求接口</th>
            <th>状态码</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="l in opLogs" :key="l.id">
            <td class="tnum muted" style="white-space: nowrap">{{ fmtTime(l.createdAt) }}</td>
            <td><strong>{{ l.username }}</strong></td>
            <td><NTag size="small" type="info" :bordered="false">{{ l.module }}</NTag></td>
            <td>{{ l.action }}</td>
            <td class="muted" style="font-family: monospace; font-size: 12px">{{ l.method }} {{ l.path }}</td>
            <td>
              <NTag size="small" :type="l.statusCode < 400 ? 'success' : 'error'" :bordered="false" class="tnum">
                {{ l.statusCode }}
              </NTag>
            </td>
          </tr>
        </tbody>
      </table>
      <NEmpty v-if="!loading && opLogs.length === 0" description="暂无操作日志记录" style="padding: 36px 0" />
    </div>
  </NCard>
</template>
