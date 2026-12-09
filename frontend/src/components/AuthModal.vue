<script setup>
import { ref, watch } from 'vue'
import { NButton, NInput, NModal, NTab, NTabs, useMessage } from 'naive-ui'
import { authApi } from '../api/auth'

const props = defineProps({
  show: { type: Boolean, default: false },
  mode: { type: String, default: 'login' }, // 'login' | 'register' | 'password'
  allowRegister: { type: Boolean, default: true },
  required: { type: Boolean, default: false },
})

const emit = defineEmits(['update:show', 'authenticated'])
const message = useMessage()

const tab = ref(props.mode === 'register' ? 'register' : 'login')
const submitting = ref(false)

const loginForm = ref({ username: '', password: '' })
const regForm = ref({ username: '', displayName: '', password: '', confirmPassword: '' })
const pwdForm = ref({ oldPassword: '', newPassword: '', confirmPassword: '' })

watch(
  () => [props.show, props.mode],
  ([visible, m]) => {
    if (visible) {
      if (m === 'register' && props.allowRegister) tab.value = 'register'
      else if (m === 'login') tab.value = 'login'
    }
  }
)

function closeModal() {
  if (props.required && props.mode !== 'password') return
  emit('update:show', false)
}

async function submitLogin() {
  if (!loginForm.value.username.trim() || !loginForm.value.password) {
    message.warning('请填写用户名和密码')
    return
  }
  submitting.value = true
  try {
    const res = await authApi.login({
      username: loginForm.value.username.trim(),
      password: loginForm.value.password,
    })
    authApi.setToken(res.token)
    message.success(`欢迎回来，${res.user.displayName}`)
    loginForm.value.password = ''
    emit('authenticated', res.user)
    emit('update:show', false)
  } catch (err) {
    message.error(err.message)
  } finally {
    submitting.value = false
  }
}

async function submitRegister() {
  if (!regForm.value.username.trim() || !regForm.value.password) {
    message.warning('请填写用户名和密码')
    return
  }
  if (regForm.value.password.length < 6) {
    message.warning('密码至少需要 6 位')
    return
  }
  if (regForm.value.password !== regForm.value.confirmPassword) {
    message.warning('两次输入的密码不一致')
    return
  }
  submitting.value = true
  try {
    const res = await authApi.register({
      username: regForm.value.username.trim(),
      displayName: regForm.value.displayName.trim() || regForm.value.username.trim(),
      password: regForm.value.password,
    })
    authApi.setToken(res.token)
    message.success(`账号创建成功，欢迎 ${res.user.displayName}`)
    regForm.value = { username: '', displayName: '', password: '', confirmPassword: '' }
    emit('authenticated', res.user)
    emit('update:show', false)
  } catch (err) {
    message.error(err.message)
  } finally {
    submitting.value = false
  }
}

async function submitPassword() {
  if (!pwdForm.value.oldPassword || !pwdForm.value.newPassword) {
    message.warning('请完整填写原密码与新密码')
    return
  }
  if (pwdForm.value.newPassword.length < 6) {
    message.warning('新密码至少需要 6 位')
    return
  }
  if (pwdForm.value.newPassword !== pwdForm.value.confirmPassword) {
    message.warning('两次输入的新密码不一致')
    return
  }
  submitting.value = true
  try {
    await authApi.changePassword({
      oldPassword: pwdForm.value.oldPassword,
      newPassword: pwdForm.value.newPassword,
    })
    message.success('密码修改成功')
    pwdForm.value = { oldPassword: '', newPassword: '', confirmPassword: '' }
    emit('update:show', false)
  } catch (err) {
    message.error(err.message)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <NModal
    :show="show"
    preset="card"
    :title="mode === 'password' ? '修改登录密码' : 'AnchorOS 账号空间'"
    :closable="!required || mode === 'password'"
    :mask-closable="!required || mode === 'password'"
    style="width: min(440px, 94vw)"
    @update:show="(v) => (!v ? closeModal() : emit('update:show', v))"
  >
    <template v-if="mode === 'password'">
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div>
          <label class="field-label">当前密码</label>
          <NInput v-model:value="pwdForm.oldPassword" type="password" show-password-on="click" placeholder="请输入原密码" />
        </div>
        <div>
          <label class="field-label">新密码（至少 6 位）</label>
          <NInput v-model:value="pwdForm.newPassword" type="password" show-password-on="click" placeholder="请输入新密码" />
        </div>
        <div>
          <label class="field-label">确认新密码</label>
          <NInput
            v-model:value="pwdForm.confirmPassword"
            type="password"
            show-password-on="click"
            placeholder="请再次输入新密码"
            @keyup.enter="submitPassword"
          />
        </div>
        <div class="flex-row" style="justify-content: flex-end; gap: 8px; margin-top: 6px">
          <NButton @click="emit('update:show', false)">取消</NButton>
          <NButton type="primary" :loading="submitting" @click="submitPassword">确认修改</NButton>
        </div>
      </div>
    </template>

    <template v-else>
      <NTabs v-model:value="tab" type="segment" size="small" style="margin-bottom: 16px">
        <NTab name="login">账号登录</NTab>
        <NTab v-if="allowRegister" name="register">注册新空间</NTab>
      </NTabs>

      <div v-if="tab === 'login'" style="display: flex; flex-direction: column; gap: 12px">
        <div>
          <label class="field-label">用户名</label>
          <NInput v-model:value="loginForm.username" placeholder="例如：admin" @keyup.enter="submitLogin" />
        </div>
        <div>
          <label class="field-label">密码</label>
          <NInput
            v-model:value="loginForm.password"
            type="password"
            show-password-on="click"
            placeholder="请输入密码"
            @keyup.enter="submitLogin"
          />
        </div>
        <div class="muted" style="font-size: 12px; background: var(--bg-soft); padding: 8px 10px; border-radius: 8px">
          默认管理员账号：<code>admin</code> / <code>anchor123</code>（首次登录后建议在“我的”中修改密码）。
        </div>
        <div class="flex-row" style="justify-content: flex-end; gap: 8px; margin-top: 4px">
          <NButton v-if="!required" @click="closeModal">暂不登录</NButton>
          <NButton type="primary" :loading="submitting" @click="submitLogin">登录</NButton>
        </div>
      </div>

      <div v-else style="display: flex; flex-direction: column; gap: 12px">
        <div>
          <label class="field-label">用户名（3~32位字母/数字/下划线）</label>
          <NInput v-model:value="regForm.username" placeholder="例如：sarah_2026" />
        </div>
        <div>
          <label class="field-label">昵称（可选）</label>
          <NInput v-model:value="regForm.displayName" placeholder="例如：林夕" />
        </div>
        <div>
          <label class="field-label">密码（至少 6 位）</label>
          <NInput v-model:value="regForm.password" type="password" show-password-on="click" placeholder="设置登录密码" />
        </div>
        <div>
          <label class="field-label">确认密码</label>
          <NInput
            v-model:value="regForm.confirmPassword"
            type="password"
            show-password-on="click"
            placeholder="再次输入密码"
            @keyup.enter="submitRegister"
          />
        </div>
        <div class="muted" style="font-size: 12px">
          注册后将自动为你创建独立数据空间，个人目标、日常健康、专注统计、日记与备忘严格隔离。
        </div>
        <div class="flex-row" style="justify-content: flex-end; gap: 8px; margin-top: 4px">
          <NButton v-if="!required" @click="closeModal">取消</NButton>
          <NButton type="primary" :loading="submitting" @click="submitRegister">注册并进入</NButton>
        </div>
      </div>
    </template>
  </NModal>
</template>
