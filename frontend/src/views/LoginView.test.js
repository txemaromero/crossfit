import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory } from 'vue-router'
import { ApiError } from '@/api/client'
import * as authApi from '@/api/auth'
import { createAppRouter } from '@/router'
import { useAuthStore } from '@/stores/auth'
import { tokenExpiringIn } from '@/test/jwt'
import LoginView from './LoginView.vue'

vi.mock('@/api/auth', () => ({ login: vi.fn(), register: vi.fn(), resendVerification: vi.fn() }))

async function mountLogin(path = '/login') {
  const pinia = createPinia()
  setActivePinia(pinia)
  const router = createAppRouter(createMemoryHistory())
  await router.push(path)
  await router.isReady()
  const wrapper = mount(LoginView, { global: { plugins: [pinia, router] } })
  return { wrapper, router }
}

async function fillAndSubmit(wrapper, email, password) {
  await wrapper.find('input[name="email"]').setValue(email)
  await wrapper.find('input[name="password"]').setValue(password)
  await wrapper.find('form').trigger('submit')
  await flushPromises()
}

describe('LoginView', () => {
  beforeEach(() => {
    localStorage.clear()
  })

  it('shows the brand, the form and the link to register', async () => {
    const { wrapper } = await mountLogin()

    expect(wrapper.text()).toContain('crossfit')
    expect(wrapper.text()).toContain('Sistema de seguimiento de entrenamientos CrossFit')
    expect(wrapper.find('button[type="submit"]').text()).toBe('Iniciar sesión')
    expect(wrapper.text()).toContain('¿No tienes cuenta? Regístrate aquí')
  })

  it('validates the fields before calling the API', async () => {
    const { wrapper } = await mountLogin()

    await fillAndSubmit(wrapper, 'no-es-email', '')

    expect(authApi.login).not.toHaveBeenCalled()
    expect(wrapper.text()).toContain('El email no tiene un formato válido')
    expect(wrapper.text()).toContain('La contraseña es obligatoria')
  })

  it('logs in and goes to the requested page', async () => {
    authApi.login.mockResolvedValue({
      accessToken: tokenExpiringIn(3600),
      user: { id: 5, name: 'Ana', email: 'ana@box.es', role: 'USER' },
    })
    const { wrapper, router } = await mountLogin('/login?redirect=/stats')

    await fillAndSubmit(wrapper, ' ana@box.es ', 'secreto123')

    expect(authApi.login).toHaveBeenCalledWith('ana@box.es', 'secreto123')
    expect(useAuthStore().isAuthenticated).toBe(true)
    await vi.waitFor(() => expect(router.currentRoute.value.name).toBe('stats'), { timeout: 5000 })
  })

  it('goes to the WOD of the day by default', async () => {
    authApi.login.mockResolvedValue({
      accessToken: tokenExpiringIn(3600),
      user: { id: 5, name: 'Ana', email: 'ana@box.es', role: 'USER' },
    })
    const { wrapper, router } = await mountLogin('/login?redirect=https://evil.example')

    await fillAndSubmit(wrapper, 'ana@box.es', 'secreto123')

    expect(router.currentRoute.value.name).toBe('today')
  })

  it('shows the error of wrong credentials', async () => {
    authApi.login.mockRejectedValue(
      new ApiError({ status: 401, message: 'Email o contraseña incorrectos' }),
    )
    const { wrapper, router } = await mountLogin()

    await fillAndSubmit(wrapper, 'ana@box.es', 'mala-clave')

    expect(wrapper.find('[role="alert"]').text()).toBe('Email o contraseña incorrectos')
    expect(router.currentRoute.value.name).toBe('login')
    expect(wrapper.find('button[type="submit"]').attributes('disabled')).toBeUndefined()
  })

  it('explains that the session expired', async () => {
    authApi.login.mockResolvedValue({
      accessToken: tokenExpiringIn(3600),
      user: { id: 5, name: 'Ana', email: 'ana@box.es', role: 'USER' },
    })
    const { wrapper } = await mountLogin()
    const auth = useAuthStore()
    await auth.login('ana@box.es', 'secreto123')
    auth.logout('expired')
    await flushPromises()

    expect(wrapper.find('.alert-info').text()).toBe(
      'Tu sesión ha caducado. Vuelve a iniciar sesión.',
    )
  })

  it('offers a new link when the e-mail is not confirmed yet', async () => {
    authApi.login.mockRejectedValue(
      new ApiError({
        status: 403,
        message: 'Confirma tu email con el enlace que te hemos enviado antes de iniciar sesión',
        code: 'EMAIL_NOT_VERIFIED',
      }),
    )
    authApi.resendVerification.mockResolvedValue()
    const { wrapper, router } = await mountLogin()

    await fillAndSubmit(wrapper, ' ana@box.es ', 'secreto123')

    const warning = wrapper.find('.alert-warning')
    expect(warning.text()).toContain('Confirma tu email con el enlace')
    expect(useAuthStore().isAuthenticated).toBe(false)
    expect(router.currentRoute.value.name).toBe('login')

    await warning.find('button').trigger('click')
    await flushPromises()

    expect(authApi.resendVerification).toHaveBeenCalledWith('ana@box.es')
    expect(warning.find('button').attributes('disabled')).toBeDefined()
  })
})
