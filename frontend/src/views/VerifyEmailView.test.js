import { flushPromises } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'
import * as authApi from '@/api/auth'
import { ApiError } from '@/api/client'
import { buttonByText, mountView } from '@/test/mountView'
import VerifyEmailView from './VerifyEmailView.vue'

vi.mock('@/api/auth', () => ({
  login: vi.fn(),
  register: vi.fn(),
  verifyEmail: vi.fn(),
  resendVerification: vi.fn(),
}))

const invalidLink = () =>
  new ApiError({
    status: 400,
    message: 'El enlace de confirmación no es válido, ya se ha usado o ha caducado. Pide uno nuevo',
    code: 'INVALID_VERIFICATION_LINK',
  })

describe('VerifyEmailView', () => {
  it('confirms the e-mail with the token of the link', async () => {
    authApi.verifyEmail.mockResolvedValue()

    const { wrapper } = await mountView(VerifyEmailView, {
      path: '/verify-email?token=abc-123',
      user: null,
    })

    expect(authApi.verifyEmail).toHaveBeenCalledWith('abc-123')
    expect(wrapper.text()).toContain('Email confirmado')
    expect(wrapper.text()).toContain('la cuenta ya está activa')
    expect(wrapper.find('a[href="/login"]').text()).toBe('Iniciar sesión')
  })

  it('opens also with a session started', async () => {
    authApi.verifyEmail.mockResolvedValue()

    const { router } = await mountView(VerifyEmailView, { path: '/verify-email?token=abc-123' })

    expect(router.currentRoute.value.name).toBe('verify-email')
  })

  it('offers a new link when the link is not valid', async () => {
    authApi.verifyEmail.mockRejectedValue(invalidLink())
    authApi.resendVerification.mockResolvedValue()

    const { wrapper } = await mountView(VerifyEmailView, {
      path: '/verify-email?token=caducado',
      user: null,
    })

    expect(wrapper.find('[role="alert"]').text()).toContain(
      'no es válido, ya se ha usado o ha caducado',
    )
    const resend = buttonByText(wrapper, 'Enviar un enlace nuevo')
    expect(resend.attributes('disabled')).toBeDefined()

    await wrapper.find('input[name="email"]').setValue('ana@box.es')
    await resend.trigger('click')
    await flushPromises()

    expect(authApi.resendVerification).toHaveBeenCalledWith('ana@box.es')
  })

  it('checks the e-mail before asking for a new link', async () => {
    authApi.verifyEmail.mockRejectedValue(invalidLink())
    const { wrapper } = await mountView(VerifyEmailView, {
      path: '/verify-email?token=caducado',
      user: null,
    })

    const input = wrapper.find('input[name="email"]')
    await input.setValue('no-es-email')
    await input.trigger('blur')

    expect(wrapper.text()).toContain('El email no tiene un formato válido')
    expect(buttonByText(wrapper, 'Enviar un enlace nuevo').attributes('disabled')).toBeDefined()
  })

  it('does not call the API without a token', async () => {
    const { wrapper } = await mountView(VerifyEmailView, { path: '/verify-email', user: null })

    expect(authApi.verifyEmail).not.toHaveBeenCalled()
    expect(wrapper.text()).toContain('El enlace no está completo')
  })

  it('lets the user retry when the server does not answer', async () => {
    authApi.verifyEmail
      .mockRejectedValueOnce(
        new ApiError({ status: 0, message: 'No se puede conectar con el servidor.' }),
      )
      .mockResolvedValueOnce()
    const { wrapper } = await mountView(VerifyEmailView, {
      path: '/verify-email?token=abc-123',
      user: null,
    })

    expect(wrapper.text()).toContain('No se puede conectar con el servidor.')
    await buttonByText(wrapper, 'Volver a intentarlo').trigger('click')
    await flushPromises()

    expect(authApi.verifyEmail).toHaveBeenCalledTimes(2)
    expect(wrapper.text()).toContain('Email confirmado')
  })
})
