<script setup>
import { ref, watch } from 'vue'
import { NButton, NInput, NModal, NSelect, NSwitch, NTag, useMessage } from 'naive-ui'
import { authApi } from '../api/auth'

const props = defineProps({
  show: { type: Boolean, default: false },
})

const emit = defineEmits(['update:show'])
const message = useMessage()

const users = ref([])
const loading = ref(false)
const creating = ref(false)
const showCreate = ref(false)
const createForm = ref({ username: '', displayName: '', password: '', role: 'USER' })

const roleOptions = [
  { value: 'USER', label: '普通用户' },
  { value: 'ADMIN', label: '管理员' },
]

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

watch(
  () => props.show,
  (v) => {
    if (v) loadUsers()
  }
)

async function handleCreate() {
  if (!createForm.value.username.trim() || !createForm.value.password) {
    message.warning('请填写用户名和初始密码')
    return
  }
  creating.value = true
  try {
    await authApi.createUser({
      username: createForm.value.username.trim(),
      displayName: createForm.value.displayName.trim() || createForm.value.username.trim(),
      password: createForm.value.password,
      role: createForm.value.role,
    })
    message.success('用户已创建')
    createForm.value = { username: '', displayName: '', password: '', role: 'USER' }
    showCreate.value = false
    await loadUsers()
  } catch (err) {
    message.error(err.message)
  } finally {
    creating.value = false
  }
}

async function toggleEnabled(u, val) {
  try {
    await authApi.updateUser(u.id, { enabled: val })
    u.enabled = val
    message.success(val ? `已启用 ${u.username}` : `已停用 ${u.username}`)
  } catch (err) {
    message.error(err.message)
    await loadUsers()
  }
}

async function changeRole(u, nextRole) {
  try {
    await authApi.updateUser(u.id, { role: nextRole })
    u.role = nextRole
    message.success(`已调整 ${u.username} 为${nextRole === 'ADMIN' ? '管理员' : '普通用户'}`)
  } catch (err) {
    message.error(err.message)
    await loadUsers()
  }
}
</script>

<template>
  <NModal
    :show="show"
    preset="card"
    title="多用户与权限管理（管理员）"
    style="width: min(680px, 95vw)"
    @update:show="(v) => emit('update:show', v)"
  >
    <div style="display: flex; flex-direction: column; gap: 14px">
      <div class="flex-between" style="flex-wrap: wrap; gap: 8px">
        <span class="muted" style="font-size: 12.5px">
          共 {{ users.length }} 位用户 · 管理员可新增家庭/团队成员、分配角色或停用账号
        </span>
        <NButton size="small" type="primary" @click="showCreate = !showCreate">
          {{ showCreate ? '收起新建表单' : '+ 新增用户' }}
        </NButton>
      </div>

      <div
        v-if="showCreate"
        class="panel-soft"
        style="padding: 14px; display: flex; flex-direction: column; gap: 10px"
      >
        <div class="grid-2" style="gap: 10px">
          <div>
            <label class="field-label">用户名 *</label>
            <NInput v-model:value="createForm.username" size="small" placeholder="3~32位字母数字" />
          </div>
          <div>
            <label class="field-label">显示名称</label>
            <NInput v-model:value="createForm.displayName" size="small" placeholder="例如：家人A" />
          </div>
          <div>
            <label class="field-label">初始密码（≥6位）*</label>
            <NInput v-model:value="createForm.password" size="small" type="password" show-password-on="click" />
          </div>
          <div>
            <label class="field-label">角色权限</label>
            <NSelect v-model:value="createForm.role" size="small" :options="roleOptions" />
          </div>
        </div>
        <div class="flex-row" style="justify-content: flex-end; gap: 8px">
          <NButton size="small" @click="showCreate = false">取消</NButton>
          <NButton size="small" type="primary" :loading="creating" @click="handleCreate">确认创建</NButton>
        </div>
      </div>

      <div v-if="loading" class="muted" style="text-align: center; padding: 20px">加载用户列表中...</div>
      <div v-else style="display: flex; flex-direction: column; gap: 8px; max-height: 420px; overflow-y: auto">
        <div
          v-for="u in users"
          :key="u.id"
          class="row-item"
          style="display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 10px 12px; flex-wrap: wrap"
        >
          <div style="min-width: 180px">
            <div class="flex-row" style="gap: 6px; align-items: center">
              <strong style="font-size: 14px">{{ u.displayName }}</strong>
              <span class="muted" style="font-size: 12px">@{{ u.username }}</span>
              <NTag size="tiny" :type="u.role === 'ADMIN' ? 'warning' : 'info'" :bordered="false">
                {{ u.role === 'ADMIN' ? '管理员' : '普通用户' }}
              </NTag>
              <NTag v-if="!u.enabled" size="tiny" type="error" :bordered="false">已停用</NTag>
            </div>
            <div class="muted tnum" style="font-size: 11.5px; margin-top: 2px">
              ID #{{ u.id }} · 创建于 {{ (u.createdAt || '').slice(0, 10) }}
            </div>
          </div>

          <div class="flex-row" style="gap: 10px; align-items: center">
            <NSelect
              :value="u.role"
              size="tiny"
              style="width: 104px"
              :options="roleOptions"
              @update:value="(val) => changeRole(u, val)"
            />
            <NSwitch :value="u.enabled" size="small" @update:value="(val) => toggleEnabled(u, val)" />
          </div>
        </div>
      </div>
    </div>
  </NModal>
</template>
