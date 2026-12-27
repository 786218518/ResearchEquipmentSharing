import { reactive, computed } from 'vue'
import { authApi } from '@/api/services'
import { getToken, setToken, onUnauthorized } from '@/api/http'
import { ROLE_MAP } from '@/constants/domain'

const state = reactive({
  user: null,
  token: getToken(),
  ready: false,
  loading: false,
  lastAuthNotice: ''
})

let initPromise = null

export function useAuth() {
  const isAuthenticated = computed(() => Boolean(state.token && state.user))
  const role = computed(() => state.user?.role || '')
  const workspacePath = computed(() => ROLE_MAP[state.user?.role]?.home || '/login')

  function clearSession(notice = '') {
    state.user = null
    state.token = ''
    setToken('')
    if (notice) state.lastAuthNotice = notice
  }

  function consumeAuthNotice() {
    const msg = state.lastAuthNotice
    state.lastAuthNotice = ''
    return msg
  }

  async function init(force = false) {
    if (initPromise && !force) return initPromise
    if (!state.token) {
      state.user = null
      state.ready = true
      initPromise = Promise.resolve(null)
      return initPromise
    }
    state.loading = true
    initPromise = authApi
      .me()
      .then((user) => {
        state.user = user
        return user
      })
      .catch(() => {
        clearSession()
        return null
      })
      .finally(() => {
        state.loading = false
        state.ready = true
      })
    return initPromise
  }

  async function login(username, password) {
    const data = await authApi.login({ username, password })
    state.token = data.token
    state.user = data.user
    state.ready = true
    state.lastAuthNotice = ''
    setToken(data.token)
    initPromise = Promise.resolve(data.user)
    return data.user
  }

  async function register(username, password, name) {
    await authApi.register({ username, password, name })
    return login(username, password)
  }

  async function logout() {
    try {
      if (state.token) {
        await authApi.logout()
      }
    } catch {
      // ignore logout network errors
    } finally {
      clearSession()
      initPromise = Promise.resolve(null)
    }
  }

  return {
    state,
    isAuthenticated,
    role,
    workspacePath,
    init,
    login,
    register,
    logout,
    clearSession,
    consumeAuthNotice
  }
}

onUnauthorized((message) => {
  const { clearSession } = useAuth()
  clearSession(message)
})
