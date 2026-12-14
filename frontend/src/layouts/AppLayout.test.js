import { afterEach, describe, expect, it, vi } from 'vitest'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { ADMIN, ATHLETE, buttonByText, mountView } from '@/test/mountView'
import AppLayout from './AppLayout.vue'

vi.mock('@/api/wods', () => ({ getTodayWods: vi.fn().mockResolvedValue([]) }))

afterEach(() => {
  document.body.innerHTML = ''
})

describe('AppLayout', () => {
  it('shows the athlete menu without administration', async () => {
    const { wrapper } = await mountView(AppLayout, { user: ATHLETE, stubs: { RouterView: true } })

    expect(wrapper.find('.sidebar__panel').text()).toBe('Panel usuario')
    expect(wrapper.findAll('.sidebar__link').map((link) => link.text())).toEqual([
      'WOD del día',
      'WODs',
      'Benchmarks',
      'Récords',
      'Estadísticas',
      'Historial',
      'Proponer WOD',
      'Cronómetro',
      'Perfil',
    ])
    expect(wrapper.text()).not.toContain('Administración')
    expect(wrapper.find('.sidebar__user').text()).toBe('Ana')
  })

  it('warns when there is no connection', async () => {
    const { wrapper } = await mountView(AppLayout, { user: ATHLETE, stubs: { RouterView: true } })
    expect(wrapper.find('.offline-banner').exists()).toBe(false)

    const onLine = vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(false)
    window.dispatchEvent(new Event('offline'))
    await wrapper.vm.$nextTick()
    expect(wrapper.find('.offline-banner').text()).toContain('El cronómetro funciona')

    onLine.mockReturnValue(true)
    window.dispatchEvent(new Event('online'))
    await wrapper.vm.$nextTick()
    expect(wrapper.find('.offline-banner').exists()).toBe(false)
    onLine.mockRestore()
  })

  it('adds the administration section for administrators', async () => {
    const { wrapper } = await mountView(AppLayout, { user: ADMIN, stubs: { RouterView: true } })

    expect(wrapper.find('.sidebar__panel').text()).toBe('Panel administrador')
    expect(wrapper.find('.sidebar__section').text()).toBe('Administración')
    expect(wrapper.findAll('.sidebar__link')).toHaveLength(13)
  })

  it('opens the drawer on mobile and closes it when navigating', async () => {
    const { wrapper, router } = await mountView(AppLayout, {
      user: ATHLETE,
      stubs: { RouterView: true },
    })

    await wrapper.find('.topbar__menu').trigger('click')
    expect(wrapper.classes()).toContain('app-layout--drawer-open')
    expect(wrapper.find('.topbar__menu').attributes('aria-expanded')).toBe('true')

    await router.push('/timer')
    await wrapper.vm.$nextTick()
    expect(wrapper.classes()).not.toContain('app-layout--drawer-open')
  })

  it('logs out', async () => {
    const { wrapper } = await mountView(AppLayout, { user: ATHLETE, stubs: { RouterView: true } })

    await buttonByText(wrapper, 'Cerrar sesión').trigger('click')

    expect(useAuthStore().isAuthenticated).toBe(false)
    expect(useUiStore().toasts[0].message).toBe('Has cerrado la sesión')
  })
})
