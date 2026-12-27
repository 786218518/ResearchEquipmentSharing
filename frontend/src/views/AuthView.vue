<template>
  <div class="auth-page">
    <div class="container auth-wrap">
      <div class="auth-card card">
        <div class="auth-brand">
          <AppLogo :size="40" />
          <div>
            <h1 class="auth-title">{{ isRegister ? '注册普通用户账号' : '登录科研设备共享平台' }}</h1>
            <p class="auth-sub">
              {{ isRegister ? '注册成功后将自动登录并进入个人工作台' : '登录后进入对应角色工作台办理预约与审核' }}
            </p>
          </div>
        </div>

        <div class="auth-tabs">
          <RouterLink to="/login" class="auth-tab" :class="{ active: !isRegister }">账号登录</RouterLink>
          <RouterLink to="/register" class="auth-tab" :class="{ active: isRegister }">用户注册</RouterLink>
        </div>

        <div v-if="notice" class="alert alert-warning">
          <AlertCircle :size="17" />
          <span>{{ notice }}</span>
        </div>

        <div v-if="errorMsg" class="alert alert-error">
          <AlertCircle :size="17" />
          <span>{{ errorMsg }}</span>
        </div>

        <form class="auth-form" @submit.prevent="handleSubmit">
          <div class="field">
            <label class="field-label" for="auth-username">
              用户名<span class="field-required">*</span>
            </label>
            <input
              id="auth-username"
              v-model="form.username"
              type="text"
              class="input"
              maxlength="32"
              autocomplete="username"
              placeholder="请输入用户名"
              required
            />
          </div>

          <div v-if="isRegister" class="field">
            <label class="field-label" for="auth-name">
              姓名 / 昵称<span class="field-required">*</span>
            </label>
            <input
              id="auth-name"
              v-model="form.name"
              type="text"
              class="input"
              maxlength="32"
              placeholder="请输入显示姓名"
              required
            />
          </div>

          <div class="field">
            <label class="field-label" for="auth-password">
              密码<span class="field-required">*</span>
            </label>
            <input
              id="auth-password"
              v-model="form.password"
              type="password"
              class="input"
              :autocomplete="isRegister ? 'new-password' : 'current-password'"
              placeholder="请输入密码"
              required
            />
          </div>

          <div v-if="isRegister" class="field">
            <label class="field-label" for="auth-confirm">
              确认密码<span class="field-required">*</span>
            </label>
            <input
              id="auth-confirm"
              v-model="form.confirmPassword"
              type="password"
              class="input"
              autocomplete="new-password"
              placeholder="请再次输入密码"
              required
            />
          </div>

          <button type="submit" class="btn btn-primary btn-lg full-btn" :disabled="submitting">
            {{ submitting ? '正在处理...' : isRegister ? '注册并登录' : '立即登录' }}
          </button>
        </form>

        <p class="auth-foot">
          <template v-if="isRegister">
            新注册账号固定为普通用户权限；管理单位与主管部门账号由系统初始化配置。
          </template>
          <template v-else>
            还没有账号？<RouterLink to="/register" class="link">注册普通用户</RouterLink>
          </template>
        </p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { AlertCircle } from 'lucide-vue-next'
import AppLogo from '@/components/AppLogo.vue'
import { useAuth } from '@/stores/auth'
import { useToast } from '@/stores/toast'
import { ROLE_MAP } from '@/constants/domain'

const route = useRoute()
const router = useRouter()
const auth = useAuth()
const toast = useToast()

const isRegister = computed(() => route.meta.mode === 'register')
const notice = ref(auth.consumeAuthNotice())
const errorMsg = ref('')
const submitting = ref(false)

const form = reactive({
  username: '',
  name: '',
  password: '',
  confirmPassword: ''
})

watch(isRegister, () => {
  errorMsg.value = ''
})

async function handleSubmit() {
  errorMsg.value = ''
  const username = form.username.trim()
  if (!username) {
    errorMsg.value = '请输入用户名'
    return
  }
  if (!form.password) {
    errorMsg.value = '请输入密码'
    return
  }
  if (isRegister.value) {
    if (username.length < 3 || username.length > 32) {
      errorMsg.value = '用户名长度需为3至32位'
      return
    }
    if (!form.name.trim() || form.name.trim().length > 32) {
      errorMsg.value = '姓名长度需为1至32字'
      return
    }
    if (form.password.length < 6 || form.password.length > 64) {
      errorMsg.value = '密码长度需为6至64位'
      return
    }
    if (form.password !== form.confirmPassword) {
      errorMsg.value = '两次输入的密码不一致'
      return
    }
  }

  submitting.value = true
  try {
    const user = isRegister.value
      ? await auth.register(username, form.password, form.name.trim())
      : await auth.login(username, form.password)
    toast.success(isRegister.value ? '注册成功，已自动登录' : `欢迎回来，${user.name || user.username}`)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    if (redirect && redirect.startsWith('/')) {
      router.replace(redirect)
    } else {
      router.replace(ROLE_MAP[user.role]?.home || '/')
    }
  } catch (err) {
    errorMsg.value = err.message
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.auth-page {
  padding: 56px 0 72px;
  min-height: calc(100vh - 240px);
  display: flex;
  align-items: center;
}

.auth-wrap {
  display: flex;
  justify-content: center;
}

.auth-card {
  width: 100%;
  max-width: 440px;
  padding: 32px;
  display: flex;
  flex-direction: column;
  gap: 18px;
  box-shadow: var(--shadow-md);
}

.auth-brand {
  display: flex;
  align-items: center;
  gap: 14px;
}

.auth-title {
  margin: 0;
  font-size: 20px;
  font-weight: 700;
  color: var(--text-main);
}

.auth-sub {
  margin: 3px 0 0;
  font-size: 13px;
  color: var(--text-muted);
}

.auth-tabs {
  display: grid;
  grid-template-columns: 1fr 1fr;
  background: var(--surface-subtle);
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  padding: 3px;
}

.auth-tab {
  text-align: center;
  padding: 8px 0;
  font-size: 14px;
  font-weight: 500;
  color: var(--text-muted);
  border-radius: 5px;
}

.auth-tab.active {
  background: var(--surface);
  color: var(--brand-primary);
  font-weight: 600;
  box-shadow: var(--shadow-sm);
}

.auth-form {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.full-btn {
  width: 100%;
  margin-top: 4px;
}

.auth-foot {
  margin: 0;
  text-align: center;
  font-size: 13px;
  color: var(--text-muted);
}

.link {
  color: var(--brand-primary);
  font-weight: 600;
}

.link:hover {
  text-decoration: underline;
}

@media (max-width: 480px) {
  .auth-card {
    padding: 24px 20px;
  }
}
</style>
