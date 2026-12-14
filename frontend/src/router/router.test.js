import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import { createMemoryHistory } from 'vue-router'
import { SESSION_STORAGE_KEY } from '@/stores/auth'
import { tokenExpiringIn } from '@/test/jwt'
import { pageTitle, resolveNavigation, safeRedirect } from './guards'
import { createAppRouter } from './index'

const route = (fullPath, ...metas) => ({ fullPath, matched: metas.map((meta) => ({ meta })) })
const ANONYMOUS = { isAuthenticated: false, isAdmin: false }
const ATHLETE = { isAuthenticated: true, isAdmin: false }
const ADMIN = { isAuthenticated: true, isAdmin: true }

describe('resolveNavigation', () => {
  it('sends anonymous users to the login remembering the page', () => {
    expect(resolveNavigation(route('/history', { requiresAuth: true }, {}), ANONYMOUS)).toEqual({
      name: 'login',
      query: { redirect: '/history' },
    })
    expect(resolveNavigation(route('/', { requiresAuth: true }), ANONYMOUS)).toEqual({
      name: 'login',
      query: {},
    })
  })

  it('keeps athletes out of the administration', () => {
    const adminRoute = route('/admin/users', { requiresAuth: true }, { requiresAdmin: true }, {})

    expect(resolveNavigation(adminRoute, ATHLETE)).toEqual({ name: 'today' })
    expect(resolveNavigation(adminRoute, ADMIN)).toBe(true)
  })

  it('sends authenticated users away from login and register', () => {
    expect(resolveNavigation(route('/login', { guestOnly: true }), ATHLETE)).toEqual({
      name: 'today',
    })
    expect(resolveNavigation(route('/login', { guestOnly: true }), ANONYMOUS)).toBe(true)
  })

  it('lets everybody see public pages', () => {
    expect(resolveNavigation(route('/no-existe', {}), ANONYMOUS)).toBe(true)
  })
})

describe('helpers', () => {
  it.each([
    ['/history', '/history'],
    ['/wods?type=AMRAP', '/wods?type=AMRAP'],
    ['//evil.example', '/'],
    ['https://evil.example', '/'],
    [undefined, '/'],
    [['/a'], '/'],
  ])('safeRedirect(%s) = %s', (target, expected) => {
    expect(safeRedirect(target)).toBe(expected)
  })

  it('builds the tab title from the deepest route with a title', () => {
    expect(pageTitle(route('/prs', {}, { title: 'Récords personales' }))).toBe(
      'Récords personales · crossfit',
    )
    expect(pageTitle(route('/x', {}))).toBe('crossfit')
  })
})

describe('app router', () => {
  beforeEach(() => {
    localStorage.clear()
    setActivePinia(createPinia())
  })

  it('redirects anonymous users to the login', async () => {
    const router = createAppRouter(createMemoryHistory())

    await router.push('/stats')

    expect(router.currentRoute.value.name).toBe('login')
    expect(router.currentRoute.value.query.redirect).toBe('/stats')
    expect(document.title).toBe('Iniciar sesión · crossfit')
  })

  it('lets athletes in, but not into the administration', async () => {
    localStorage.setItem(
      SESSION_STORAGE_KEY,
      JSON.stringify({ token: tokenExpiringIn(600), user: { id: 5, role: 'USER', name: 'Ana' } }),
    )
    const router = createAppRouter(createMemoryHistory())

    await router.push('/wods/7/result')
    expect(router.currentRoute.value.name).toBe('wod-result')

    await router.push('/admin/users')
    expect(router.currentRoute.value.name).toBe('today')
  })

  it('opens the administration to administrators', async () => {
    localStorage.setItem(
      SESSION_STORAGE_KEY,
      JSON.stringify({
        token: tokenExpiringIn(600),
        user: { id: 1, role: 'ADMIN', name: 'Admin' },
      }),
    )
    const router = createAppRouter(createMemoryHistory())

    await router.push('/admin')

    expect(router.currentRoute.value.name).toBe('admin-users')
  })

  it('shows the not found page for unknown paths', async () => {
    const router = createAppRouter(createMemoryHistory())

    await router.push('/esto/no/existe')

    expect(router.currentRoute.value.name).toBe('not-found')
  })
})
