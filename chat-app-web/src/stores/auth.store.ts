import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { authApi, type RegisterPayload } from '@/api/auth.api'
import { setAccessToken, setLogoutHandler, setRefreshHandler } from '@/api/http'
import type { Me, User } from '@/types'
import router from '@/router'

const REFRESH_KEY = 'chat.refreshToken'

export const useAuthStore = defineStore('auth', () => {
  const accessToken = ref<string | null>(null)
  const refreshToken = ref<string | null>(localStorage.getItem(REFRESH_KEY))
  const user = ref<User | Me | null>(null)
  const ready = ref(false) // true once bootstrap has settled

  const isAuthenticated = computed(() => !!accessToken.value && !!user.value)

  function applyTokens(at: string, rt: string) {
    accessToken.value = at
    refreshToken.value = rt
    setAccessToken(at)
    localStorage.setItem(REFRESH_KEY, rt)
  }

  function clearSession() {
    accessToken.value = null
    refreshToken.value = null
    user.value = null
    setAccessToken(null)
    localStorage.removeItem(REFRESH_KEY)
  }

  async function register(payload: RegisterPayload) {
    const res = await authApi.register(payload)
    applyTokens(res.accessToken, res.refreshToken)
    user.value = res.user
  }

  async function login(identifier: string, password: string) {
    const res = await authApi.login(identifier, password)
    applyTokens(res.accessToken, res.refreshToken)
    user.value = res.user
  }

  /** Used by the http interceptor on 401; returns the fresh access token. */
  async function doRefresh(): Promise<string> {
    if (!refreshToken.value) throw new Error('No refresh token')
    const res = await authApi.refresh(refreshToken.value)
    applyTokens(res.accessToken, res.refreshToken)
    user.value = res.user
    return res.accessToken
  }

  async function logout() {
    const rt = refreshToken.value
    clearSession()
    if (rt) await authApi.logout(rt).catch(() => undefined)
    if (router.currentRoute.value.name !== 'login') {
      router.push({ name: 'login' })
    }
  }

  /** Restore a session from the persisted refresh token on app start. */
  async function bootstrap() {
    if (refreshToken.value) {
      try {
        await doRefresh()
      } catch {
        clearSession()
      }
    }
    ready.value = true
  }

  // Wire the http layer to this store (runs once on first use).
  setRefreshHandler(doRefresh)
  setLogoutHandler(() => {
    clearSession()
    router.push({ name: 'login' })
  })

  return {
    accessToken,
    refreshToken,
    user,
    ready,
    isAuthenticated,
    register,
    login,
    logout,
    bootstrap,
  }
})
