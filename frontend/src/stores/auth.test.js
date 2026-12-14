import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import * as authApi from '@/api/auth'
import { fakeJwt, tokenExpiringIn } from '@/test/jwt'
import { SESSION_STORAGE_KEY, useAuthStore } from './auth'

vi.mock('@/api/auth', () => ({ login: vi.fn(), register: vi.fn() }))

const ANA = { id: 5, email: 'ana@box.es', name: 'Ana', role: 'USER' }
const ADMIN = { id: 1, email: 'admin@box.es', name: 'Admin', role: 'ADMIN' }

function storeSession(token, user) {
  localStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify({ token, user }))
}

describe('auth store', () => {
  beforeEach(() => {
    localStorage.clear()
    setActivePinia(createPinia())
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it('starts without session', () => {
    const auth = useAuthStore()

    expect(auth.isAuthenticated).toBe(false)
    expect(auth.isAdmin).toBe(false)
    expect(auth.token).toBeNull()
  })

  it('logs in and persists the session', async () => {
    const token = tokenExpiringIn(3600)
    authApi.login.mockResolvedValue({
      accessToken: token,
      tokenType: 'Bearer',
      expiresIn: 3600,
      user: ANA,
    })
    const auth = useAuthStore()

    await expect(auth.login('ana@box.es', 'secreto123')).resolves.toEqual(ANA)

    expect(authApi.login).toHaveBeenCalledWith('ana@box.es', 'secreto123')
    expect(auth.isAuthenticated).toBe(true)
    expect(auth.isAdmin).toBe(false)
    expect(auth.expiresAt).toBeGreaterThan(Date.now())
    expect(JSON.parse(localStorage.getItem(SESSION_STORAGE_KEY))).toEqual({ token, user: ANA })
  })

  it('propagates login errors without a session', async () => {
    authApi.login.mockRejectedValue(new Error('Email o contraseña incorrectos'))
    const auth = useAuthStore()

    await expect(auth.login('ana@box.es', 'mala')).rejects.toThrow('incorrectos')
    expect(auth.isAuthenticated).toBe(false)
  })

  it('registers without opening a session: the e-mail has to be confirmed first', async () => {
    authApi.register.mockResolvedValue({ ...ANA, emailVerified: false })
    const auth = useAuthStore()
    const payload = { email: 'ana@box.es', password: 'secreto123', name: 'Ana' }

    const created = await auth.register(payload)

    expect(authApi.register).toHaveBeenCalledWith(payload)
    expect(created.emailVerified).toBe(false)
    expect(authApi.login).not.toHaveBeenCalled()
    expect(auth.isAuthenticated).toBe(false)
  })

  it('restores a valid session from localStorage', () => {
    storeSession(tokenExpiringIn(600, { role: 'ADMIN' }), ADMIN)

    const auth = useAuthStore()

    expect(auth.isAuthenticated).toBe(true)
    expect(auth.isAdmin).toBe(true)
  })

  it('discards expired or corrupted sessions', () => {
    storeSession(tokenExpiringIn(-10), ANA)
    expect(useAuthStore().isAuthenticated).toBe(false)
    expect(localStorage.getItem(SESSION_STORAGE_KEY)).toBeNull()

    setActivePinia(createPinia())
    localStorage.setItem(SESSION_STORAGE_KEY, '{no es json')
    expect(useAuthStore().isAuthenticated).toBe(false)
  })

  it('accepts tokens without expiry claim', () => {
    storeSession(fakeJwt({ sub: '5' }), ANA)

    const auth = useAuthStore()

    expect(auth.isAuthenticated).toBe(true)
    expect(auth.expiresAt).toBeNull()
  })

  it('ends the session when the token expires', async () => {
    vi.useFakeTimers()
    authApi.login.mockResolvedValue({ accessToken: tokenExpiringIn(5), user: ANA })
    const auth = useAuthStore()
    await auth.login('ana@box.es', 'secreto123')

    vi.advanceTimersByTime(4000)
    expect(auth.isAuthenticated).toBe(true)
    vi.advanceTimersByTime(2000)

    expect(auth.isAuthenticated).toBe(false)
    expect(auth.endReason).toBe('expired')
    expect(localStorage.getItem(SESSION_STORAGE_KEY)).toBeNull()
  })

  it('logs out on demand and keeps the first reason', async () => {
    authApi.login.mockResolvedValue({ accessToken: tokenExpiringIn(600), user: ANA })
    const auth = useAuthStore()
    await auth.login('ana@box.es', 'secreto123')

    auth.logout('expired')
    auth.logout('expired')

    expect(auth.isAuthenticated).toBe(false)
    expect(auth.endReason).toBe('expired')
    auth.logout()
    expect(auth.endReason).toBe('logout')
  })

  it('updates the stored profile', async () => {
    authApi.login.mockResolvedValue({ accessToken: tokenExpiringIn(600), user: ANA })
    const auth = useAuthStore()
    await auth.login('ana@box.es', 'secreto123')

    auth.setUser({ ...ANA, name: 'Ana María' })

    expect(JSON.parse(localStorage.getItem(SESSION_STORAGE_KEY)).user.name).toBe('Ana María')
  })
})
