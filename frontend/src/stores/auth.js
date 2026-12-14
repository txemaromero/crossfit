import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import * as authApi from '@/api/auth'
import { expiresAtMillis } from '@/utils/jwt'

export const SESSION_STORAGE_KEY = 'wodtracker.session'

/** setTimeout cannot wait longer than ~24.8 days. */
const MAX_TIMEOUT_MS = 2_147_483_647

/**
 * Session of the user: JWT and profile, persisted in localStorage. The session ends by itself when the token
 * expires (`exp` claim) or when the API answers 401.
 */
export const useAuthStore = defineStore('auth', () => {
  const token = ref(null)
  const user = ref(null)
  const expiresAt = ref(null)
  /** Why the last session ended: 'logout' | 'expired' | null. */
  const endReason = ref(null)
  let expiryTimer = null

  const isAuthenticated = computed(() => token.value != null && user.value != null)
  const isAdmin = computed(() => isAuthenticated.value && user.value.role === 'ADMIN')

  function persist() {
    localStorage.setItem(
      SESSION_STORAGE_KEY,
      JSON.stringify({ token: token.value, user: user.value }),
    )
  }

  function clear(reason) {
    clearTimeout(expiryTimer)
    expiryTimer = null
    token.value = null
    user.value = null
    expiresAt.value = null
    endReason.value = reason
    localStorage.removeItem(SESSION_STORAGE_KEY)
  }

  function scheduleExpiry() {
    clearTimeout(expiryTimer)
    if (expiresAt.value == null) return
    const delay = Math.min(Math.max(expiresAt.value - Date.now(), 0), MAX_TIMEOUT_MS)
    expiryTimer = setTimeout(() => {
      if (expiresAt.value != null && expiresAt.value <= Date.now()) {
        clear('expired')
      } else {
        scheduleExpiry()
      }
    }, delay)
  }

  /** Starts a session; returns false (and keeps no session) if the token is already expired. */
  function startSession(accessToken, profile) {
    const expiry = expiresAtMillis(accessToken)
    if (expiry != null && expiry <= Date.now()) {
      clear('expired')
      return false
    }
    token.value = accessToken
    user.value = profile
    expiresAt.value = expiry
    endReason.value = null
    persist()
    scheduleExpiry()
    return true
  }

  function readStoredSession() {
    try {
      return JSON.parse(localStorage.getItem(SESSION_STORAGE_KEY))
    } catch {
      return null
    }
  }

  function restore() {
    const saved = readStoredSession()
    if (saved?.token && saved?.user) {
      startSession(saved.token, saved.user)
    } else {
      localStorage.removeItem(SESSION_STORAGE_KEY)
    }
  }

  async function login(email, password) {
    const response = await authApi.login(email, password)
    startSession(response.accessToken, response.user)
    return response.user
  }

  /** Creates the account. There is no session until its e-mail is confirmed with the link. */
  function register(payload) {
    return authApi.register(payload)
  }

  /** @param {'logout'|'expired'} reason */
  function logout(reason = 'logout') {
    if (token.value != null || reason === 'logout') {
      clear(reason)
    }
  }

  /** Keeps the stored profile in step after editing it. */
  function setUser(profile) {
    user.value = profile
    persist()
  }

  restore()

  return {
    token,
    user,
    expiresAt,
    endReason,
    isAuthenticated,
    isAdmin,
    login,
    register,
    logout,
    setUser,
  }
})
