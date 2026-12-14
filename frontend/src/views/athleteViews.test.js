import { flushPromises } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api/client'
import * as proposalsApi from '@/api/proposals'
import * as resultsApi from '@/api/results'
import * as usersApi from '@/api/users'
import * as wodsApi from '@/api/wods'
import { useUiStore } from '@/stores/ui'
import { buttonByText, mountView } from '@/test/mountView'
import { todayIso } from '@/utils/dates'
import HistoryView from './HistoryView.vue'
import ProfileView from './ProfileView.vue'
import ProposeView from './ProposeView.vue'
import RegisterView from './RegisterView.vue'
import TodayView from './TodayView.vue'
import WodResultView from './WodResultView.vue'
import WodsView from './WodsView.vue'

vi.mock('@/api/wods', () => ({ getTodayWods: vi.fn(), getWod: vi.fn(), listWods: vi.fn() }))
vi.mock('@/api/results', () => ({
  registerResult: vi.fn(),
  updateResult: vi.fn(),
  deleteResult: vi.fn(),
  listMyResults: vi.fn(),
}))
vi.mock('@/api/proposals', () => ({ listMyProposals: vi.fn(), createProposal: vi.fn() }))
vi.mock('@/api/users', () => ({
  getProfile: vi.fn(),
  updateProfile: vi.fn(),
  changePassword: vi.fn(),
}))
vi.mock('@/api/auth', () => ({ login: vi.fn(), register: vi.fn(), resendVerification: vi.fn() }))

const TODAY = todayIso()
const FRAN = {
  id: 1,
  name: 'Fran',
  description: '21-15-9\nThrusters\nPull-ups',
  type: 'FOR_TIME',
  date: TODAY,
  approved: true,
  myResult: null,
}
const page = (content) => ({
  content,
  page: 0,
  size: 20,
  totalElements: content.length,
  totalPages: 1,
  first: true,
  last: true,
})

afterEach(() => {
  document.body.innerHTML = ''
})

describe('TodayView', () => {
  it('shows the WODs of today', async () => {
    wodsApi.getTodayWods.mockResolvedValue([FRAN])

    const { wrapper } = await mountView(TodayView)

    expect(wrapper.find('h1').text()).toBe('WOD del día')
    expect(wrapper.text()).toContain('Fran')
    expect(wrapper.text()).toContain('Añadir resultado')
  })

  it('has an empty state', async () => {
    wodsApi.getTodayWods.mockResolvedValue([])

    const { wrapper } = await mountView(TodayView)

    expect(wrapper.text()).toContain('Hoy no hay ningún WOD programado')
  })

  it('shows errors and retries', async () => {
    wodsApi.getTodayWods.mockRejectedValueOnce(new ApiError({ status: 0, message: 'Sin conexión' }))
    wodsApi.getTodayWods.mockResolvedValueOnce([FRAN])

    const { wrapper } = await mountView(TodayView)
    expect(wrapper.text()).toContain('Sin conexión')

    await buttonByText(wrapper, 'Reintentar').trigger('click')
    await flushPromises()
    expect(wrapper.text()).toContain('Fran')
  })
})

describe('WodsView', () => {
  it('filters the catalogue and goes back to the first page', async () => {
    wodsApi.listWods.mockResolvedValue(page([FRAN]))

    const { wrapper } = await mountView(WodsView, { path: '/wods' })
    expect(wodsApi.listWods).toHaveBeenLastCalledWith(
      expect.objectContaining({ page: 0, size: 10, sort: 'date,desc', type: '' }),
    )
    expect(wrapper.text()).toContain('Fran')

    await wrapper.find('select').setValue('AMRAP')
    await flushPromises()
    expect(wodsApi.listWods).toHaveBeenLastCalledWith(
      expect.objectContaining({ type: 'AMRAP', page: 0 }),
    )

    wodsApi.listWods.mockResolvedValue(page([]))
    await buttonByText(wrapper, 'Limpiar filtros').trigger('click')
    await flushPromises()
    expect(wrapper.text()).toContain('No hay WODs que coincidan')
  })
})

describe('WodResultView', () => {
  it('registers a new result and returns to the WOD of the day', async () => {
    wodsApi.getWod.mockResolvedValue(FRAN)
    resultsApi.registerResult.mockResolvedValue({
      id: 9,
      result: '04:05',
      createdAt: `${TODAY}T10:00:00`,
    })

    const { wrapper, router } = await mountView(WodResultView, {
      path: '/wods/1/result',
      props: { id: 1 },
    })
    expect(wrapper.text()).toContain('WOD: Fran · For Time')

    await wrapper.find('input[name="minutes"]').setValue('4')
    await wrapper.find('input[name="seconds"]').setValue('5')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(resultsApi.registerResult).toHaveBeenCalledWith(1, '04:05')
    expect(useUiStore().toasts[0].message).toBe('Resultado guardado')
    expect(router.currentRoute.value.name).toBe('today')
  })

  it('shows the format error returned by the API on the form', async () => {
    wodsApi.getWod.mockResolvedValue(FRAN)
    resultsApi.registerResult.mockRejectedValue(
      new ApiError({ status: 400, message: 'x', fieldErrors: { result: 'Formato no válido' } }),
    )

    const { wrapper } = await mountView(WodResultView, { path: '/wods/1/result', props: { id: 1 } })
    await wrapper.find('input[name="minutes"]').setValue('4')
    await wrapper.find('input[name="seconds"]').setValue('5')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(wrapper.find('[role="alert"]').text()).toBe('Formato no válido')
  })

  it('edits and deletes an existing result', async () => {
    const withResult = {
      ...FRAN,
      myResult: { id: 9, result: '04:05', createdAt: `${TODAY}T10:00:00` },
    }
    wodsApi.getWod.mockResolvedValueOnce(withResult).mockResolvedValue(FRAN)
    resultsApi.updateResult.mockResolvedValue({
      id: 9,
      result: '03:59',
      createdAt: `${TODAY}T10:00:00`,
    })
    resultsApi.deleteResult.mockResolvedValue(undefined)

    const { wrapper } = await mountView(WodResultView, { path: '/wods/1/result', props: { id: 1 } })
    expect(wrapper.find('h1').text()).toBe('Mi resultado')
    expect(wrapper.find('input[name="minutes"]').element.value).toBe('4')

    await buttonByText(wrapper, 'Eliminar').trigger('click')
    await wrapper.find('.modal .btn-danger').trigger('click')
    await flushPromises()

    expect(resultsApi.deleteResult).toHaveBeenCalledWith(9)
    expect(wrapper.find('h1').text()).toBe('Introducir resultado')
  })

  it('reports WODs that cannot be loaded', async () => {
    wodsApi.getWod.mockRejectedValue(
      new ApiError({ status: 404, message: 'No existe ningún WOD con id 3' }),
    )

    const { wrapper } = await mountView(WodResultView, { path: '/wods/3/result', props: { id: 3 } })

    expect(wrapper.text()).toContain('No existe ningún WOD con id 3')
  })
})

describe('HistoryView', () => {
  const result = {
    id: 9,
    wodId: 1,
    wodName: 'Fran',
    wodType: 'FOR_TIME',
    wodDate: TODAY,
    result: '04:05',
    createdAt: `${TODAY}T10:00:00`,
  }

  it('lists my results and deletes them after confirming', async () => {
    resultsApi.listMyResults.mockResolvedValueOnce(page([result])).mockResolvedValue(page([]))
    resultsApi.deleteResult.mockResolvedValue(undefined)

    const { wrapper } = await mountView(HistoryView, { path: '/history' })
    expect(wrapper.find('tbody').text()).toContain('Fran')
    expect(wrapper.find('tbody').text()).toContain('04:05')

    await buttonByText(wrapper, 'Eliminar').trigger('click')
    expect(wrapper.text()).toContain('Se eliminará tu resultado en «Fran».')
    await wrapper.find('.modal .btn-danger').trigger('click')
    await flushPromises()

    expect(resultsApi.deleteResult).toHaveBeenCalledWith(9)
    expect(wrapper.text()).toContain('Todavía no has registrado ningún resultado')
  })
})

describe('ProposeView', () => {
  it('validates, sends the proposal and lists it', async () => {
    proposalsApi.listMyProposals.mockResolvedValue([])
    proposalsApi.createProposal.mockResolvedValue({
      id: 4,
      name: 'Tabata',
      description: '8 rondas',
      type: 'EMOM',
      status: 'PENDING',
      createdAt: `${TODAY}T10:00:00`,
    })

    const { wrapper } = await mountView(ProposeView, { path: '/propose' })
    expect(wrapper.text()).toContain('Sugiere un WOD para que el administrador lo revise')
    expect(wrapper.find('input[name="name"]').attributes('placeholder')).toBe(
      'Ej: Murph, Fran, etc.',
    )

    await wrapper.find('form').trigger('submit')
    expect(wrapper.text()).toContain('El nombre es obligatorio')
    expect(proposalsApi.createProposal).not.toHaveBeenCalled()

    await wrapper.find('input[name="name"]').setValue('Tabata')
    await wrapper.find('select[name="type"]').setValue('EMOM')
    await wrapper.find('textarea[name="description"]').setValue('8 rondas')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(proposalsApi.createProposal).toHaveBeenCalledWith({
      name: 'Tabata',
      type: 'EMOM',
      description: '8 rondas',
    })
    expect(wrapper.text()).toContain('Pendiente')
    expect(wrapper.find('input[name="name"]').element.value).toBe('')
  })
})

describe('ProfileView', () => {
  const profile = { id: 5, name: 'Ana', email: 'ana@box.es', role: 'USER', weight: 60, height: 165 }

  it('edits the profile', async () => {
    usersApi.getProfile.mockResolvedValue(profile)
    usersApi.updateProfile.mockResolvedValue({ ...profile, name: 'Ana María', weight: 61.5 })

    const { wrapper } = await mountView(ProfileView, { path: '/profile' })
    const name = wrapper.find('input[name="name"]')
    expect(name.element.value).toBe('Ana')
    expect(name.attributes('disabled')).toBeDefined()

    await buttonByText(wrapper, 'Editar perfil').trigger('click')
    await name.setValue('Ana María')
    await wrapper.find('input[name="weight"]').setValue('61,5')
    await buttonByText(wrapper, 'Guardar cambios').trigger('submit')
    await flushPromises()

    expect(usersApi.updateProfile).toHaveBeenCalledWith({
      name: 'Ana María',
      weight: 61.5,
      height: 165,
    })
    expect(JSON.parse(localStorage.getItem('wodtracker.session')).user.name).toBe('Ana María')
    expect(wrapper.find('input[name="name"]').attributes('disabled')).toBeDefined()
  })

  it('shows the wrong current password next to the field', async () => {
    usersApi.getProfile.mockResolvedValue(profile)
    usersApi.changePassword.mockRejectedValue(
      new ApiError({
        status: 400,
        message: 'La contraseña actual no es correcta',
        fieldErrors: { currentPassword: 'La contraseña actual no es correcta' },
      }),
    )

    const { wrapper } = await mountView(ProfileView, { path: '/profile' })
    const [current, next, confirmation] = wrapper.findAll('input[type="password"]')
    await current.setValue('mala-clave')
    await next.setValue('nueva1234')
    await confirmation.setValue('nueva1234')
    await buttonByText(wrapper, 'Cambiar contraseña').trigger('submit')
    await flushPromises()

    expect(usersApi.changePassword).toHaveBeenCalledWith({
      currentPassword: 'mala-clave',
      newPassword: 'nueva1234',
    })
    expect(wrapper.text()).toContain('La contraseña actual no es correcta')
  })
})

describe('RegisterView', () => {
  it('asks to confirm the e-mail after creating the account, without a session', async () => {
    const { login, register, resendVerification } = await import('@/api/auth')
    register.mockResolvedValue({ id: 9, email: 'ana@box.es', name: 'Ana', emailVerified: false })
    resendVerification.mockResolvedValue()

    const { wrapper, router } = await mountView(RegisterView, { path: '/register', user: null })
    await wrapper.find('input[name="name"]').setValue('Ana')
    await wrapper.find('input[name="email"]').setValue('Ana@box.es ')
    await wrapper.find('input[name="password"]').setValue('secreto123')
    await wrapper.find('input[name="passwordConfirmation"]').setValue('secreto123')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(wrapper.find('form').exists()).toBe(false)
    expect(wrapper.text()).toContain('Confirma tu email')
    expect(wrapper.text()).toContain('Te hemos enviado un email a ana@box.es')
    expect(login).not.toHaveBeenCalled()
    expect(router.currentRoute.value.name).toBe('register')

    await buttonByText(wrapper, 'Reenviar el email de confirmación').trigger('click')
    await flushPromises()
    expect(resendVerification).toHaveBeenCalledWith('ana@box.es')
    expect(wrapper.text()).toContain('Podrás pedir otro en 30 s')
  })

  it('shows a duplicated e-mail next to the field', async () => {
    const { register } = await import('@/api/auth')
    register.mockRejectedValue(
      new ApiError({ status: 409, message: 'Ya existe una cuenta con el email ana@box.es' }),
    )

    const { wrapper } = await mountView(RegisterView, { path: '/register', user: null })
    await wrapper.find('input[name="name"]').setValue('Ana')
    await wrapper.find('input[name="email"]').setValue('ana@box.es')
    await wrapper.find('input[name="password"]').setValue('secreto123')
    await wrapper.find('input[name="passwordConfirmation"]').setValue('secreto123')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(register).toHaveBeenCalledWith({
      name: 'Ana',
      email: 'ana@box.es',
      password: 'secreto123',
      weight: null,
      height: null,
    })
    expect(wrapper.find('.field-error').text()).toBe('Ya existe una cuenta con el email ana@box.es')
  })
})
