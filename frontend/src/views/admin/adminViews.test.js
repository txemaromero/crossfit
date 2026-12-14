import { flushPromises } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'
import * as benchmarksApi from '@/api/benchmarks'
import { ApiError } from '@/api/client'
import * as proposalsApi from '@/api/proposals'
import * as usersApi from '@/api/users'
import * as wodsApi from '@/api/wods'
import { useUiStore } from '@/stores/ui'
import { ADMIN, buttonByText, mountView } from '@/test/mountView'
import { todayIso } from '@/utils/dates'
import AdminBenchmarksView from './AdminBenchmarksView.vue'
import AdminProposalsView from './AdminProposalsView.vue'
import AdminUsersView from './AdminUsersView.vue'
import AdminWodsView from './AdminWodsView.vue'

vi.mock('@/api/users', () => ({
  listUsers: vi.fn(),
  listAllUsers: vi.fn(),
  createUser: vi.fn(),
  updateUser: vi.fn(),
  deleteUser: vi.fn(),
}))
vi.mock('@/api/wods', () => ({
  listWods: vi.fn(),
  createWod: vi.fn(),
  updateWod: vi.fn(),
  deleteWod: vi.fn(),
}))
vi.mock('@/api/benchmarks', () => ({
  listBenchmarks: vi.fn(),
  createBenchmark: vi.fn(),
  updateBenchmark: vi.fn(),
  deleteBenchmark: vi.fn(),
}))
vi.mock('@/api/proposals', () => ({
  listProposals: vi.fn(),
  approveProposal: vi.fn(),
  rejectProposal: vi.fn(),
}))

const page = (content) => ({
  content,
  page: 0,
  size: 15,
  totalElements: content.length,
  totalPages: 1,
  first: true,
  last: true,
})
const ANA = { id: 5, name: 'Ana', email: 'ana@box.es', role: 'USER', weight: 60, height: null }

afterEach(() => {
  document.body.innerHTML = ''
  vi.useRealTimers()
})

describe('AdminUsersView', () => {
  it('lists users and protects the own account', async () => {
    usersApi.listUsers.mockResolvedValue(page([ADMIN, ANA]))

    const { wrapper } = await mountView(AdminUsersView, { path: '/admin/users', user: ADMIN })

    const rows = wrapper.findAll('tbody tr')
    expect(rows[0].text()).toContain('Tú')
    expect(rows[0].text()).toContain('Administrador')
    expect(rows[1].text()).toContain('60 kg')
    expect(rows[0].findAll('button')[1].attributes('disabled')).toBeDefined()
  })

  it('marks the accounts whose e-mail is not confirmed yet', async () => {
    usersApi.listUsers.mockResolvedValue(
      page([
        { ...ADMIN, emailVerified: true },
        { ...ANA, emailVerified: false },
      ]),
    )

    const { wrapper } = await mountView(AdminUsersView, { path: '/admin/users', user: ADMIN })

    const rows = wrapper.findAll('tbody tr')
    expect(rows[0].text()).not.toContain('Sin confirmar')
    expect(rows[1].find('.badge-unverified').text()).toBe('Sin confirmar')
  })

  it('searches after a short pause', async () => {
    usersApi.listUsers.mockResolvedValue(page([ANA]))
    const { wrapper } = await mountView(AdminUsersView, { path: '/admin/users', user: ADMIN })
    vi.useFakeTimers()

    await wrapper.find('input[type="search"]').setValue('ana')
    vi.advanceTimersByTime(300)
    await flushPromises()

    expect(usersApi.listUsers).toHaveBeenLastCalledWith(
      expect.objectContaining({ q: 'ana', page: 0 }),
    )
  })

  it('creates users and shows duplicated e-mails on the field', async () => {
    usersApi.listUsers.mockResolvedValue(page([ADMIN]))
    usersApi.createUser
      .mockRejectedValueOnce(
        new ApiError({ status: 409, message: 'Ya existe una cuenta con el email coach@box.es' }),
      )
      .mockResolvedValueOnce({ id: 8 })
    const { wrapper } = await mountView(AdminUsersView, { path: '/admin/users', user: ADMIN })

    await buttonByText(wrapper, 'Nuevo usuario').trigger('click')
    await wrapper.find('#user-form').trigger('submit')
    expect(wrapper.text()).toContain('El email es obligatorio')

    await wrapper.find('input[name="name"]').setValue('Coach')
    await wrapper.find('input[name="email"]').setValue('coach@box.es')
    await wrapper.find('input[name="password"]').setValue('coach1234')
    await wrapper.find('select[name="role"]').setValue('ADMIN')
    await wrapper.find('#user-form').trigger('submit')
    await flushPromises()
    expect(wrapper.find('#user-form').text()).toContain(
      'Ya existe una cuenta con el email coach@box.es',
    )

    await wrapper.find('#user-form').trigger('submit')
    await flushPromises()
    expect(usersApi.createUser).toHaveBeenLastCalledWith({
      name: 'Coach',
      role: 'ADMIN',
      weight: null,
      height: null,
      email: 'coach@box.es',
      password: 'coach1234',
    })
    expect(wrapper.find('#user-form').exists()).toBe(false)
  })

  it('edits and deletes users, reporting server errors', async () => {
    usersApi.listUsers.mockResolvedValue(page([ADMIN, ANA]))
    usersApi.updateUser.mockResolvedValue({ ...ANA, role: 'ADMIN' })
    usersApi.deleteUser.mockRejectedValue(
      new ApiError({
        status: 502,
        message: 'No se han podido eliminar los datos de entrenamiento',
      }),
    )
    const { wrapper } = await mountView(AdminUsersView, { path: '/admin/users', user: ADMIN })

    await wrapper.findAll('tbody tr')[1].findAll('button')[0].trigger('click')
    expect(wrapper.find('input[name="email"]').attributes('readonly')).toBeDefined()
    await wrapper.find('select[name="role"]').setValue('ADMIN')
    await wrapper.find('#user-form').trigger('submit')
    await flushPromises()
    expect(usersApi.updateUser).toHaveBeenCalledWith(5, {
      name: 'Ana',
      role: 'ADMIN',
      weight: 60,
      height: null,
    })

    await wrapper.findAll('tbody tr')[1].findAll('button')[1].trigger('click')
    await wrapper.find('.modal .btn-danger').trigger('click')
    await flushPromises()
    expect(usersApi.deleteUser).toHaveBeenCalledWith(5)
    expect(useUiStore().toasts.at(-1)).toMatchObject({
      type: 'error',
      message: 'No se han podido eliminar los datos de entrenamiento',
    })
  })
})

describe('AdminWodsView', () => {
  const wod = {
    id: 3,
    name: 'Grace',
    description: '30 Clean and Jerks',
    type: 'FOR_TIME',
    date: todayIso(),
    approved: false,
  }

  it('creates, edits and deletes WODs', async () => {
    wodsApi.listWods.mockResolvedValue(page([wod]))
    wodsApi.createWod.mockResolvedValue({ id: 4 })
    wodsApi.updateWod.mockResolvedValue(wod)
    wodsApi.deleteWod.mockResolvedValue(undefined)
    const { wrapper } = await mountView(AdminWodsView, { path: '/admin/wods', user: ADMIN })
    expect(wrapper.find('tbody').text()).toContain('Borrador')

    await buttonByText(wrapper, 'Nuevo WOD').trigger('click')
    await wrapper.find('input[name="name"]').setValue('Helen')
    await wrapper.find('textarea[name="description"]').setValue('3 rondas')
    await wrapper.find('#wod-form').trigger('submit')
    await flushPromises()
    expect(wodsApi.createWod).toHaveBeenCalledWith({
      name: 'Helen',
      description: '3 rondas',
      type: 'FOR_TIME',
      date: todayIso(),
      approved: true,
    })

    await buttonByText(wrapper, 'Editar').trigger('click')
    await wrapper.find('input[name="approved"]').setValue(true)
    await wrapper.find('#wod-form').trigger('submit')
    await flushPromises()
    expect(wodsApi.updateWod).toHaveBeenCalledWith(3, expect.objectContaining({ approved: true }))

    await buttonByText(wrapper, 'Eliminar').trigger('click')
    expect(wrapper.text()).toContain('todos los resultados registrados en él')
    await wrapper.find('.modal .btn-danger').trigger('click')
    await flushPromises()
    expect(wodsApi.deleteWod).toHaveBeenCalledWith(3)
  })
})

describe('AdminBenchmarksView', () => {
  it('edits benchmarks and reports conflicts', async () => {
    benchmarksApi.listBenchmarks.mockResolvedValue([
      { id: 1, name: 'Fran', description: '21-15-9', type: 'FOR_TIME', myBest: null },
    ])
    benchmarksApi.updateBenchmark.mockRejectedValue(
      new ApiError({
        status: 409,
        message: 'No se puede cambiar el tipo de un benchmark que ya tiene resultados',
      }),
    )
    benchmarksApi.createBenchmark.mockResolvedValue({ id: 2 })
    const { wrapper } = await mountView(AdminBenchmarksView, {
      path: '/admin/benchmarks',
      user: ADMIN,
    })

    await buttonByText(wrapper, 'Editar').trigger('click')
    await wrapper.find('select[name="type"]').setValue('AMRAP')
    await wrapper.find('#benchmark-form').trigger('submit')
    await flushPromises()
    expect(benchmarksApi.updateBenchmark).toHaveBeenCalledWith(1, {
      name: 'Fran',
      description: '21-15-9',
      type: 'AMRAP',
    })
    expect(useUiStore().toasts.at(-1).message).toContain('No se puede cambiar el tipo')

    await buttonByText(wrapper, 'Cancelar').trigger('click')
    await buttonByText(wrapper, 'Nuevo benchmark').trigger('click')
    await wrapper.find('input[name="name"]').setValue('Nancy')
    await wrapper.find('textarea[name="description"]').setValue('5 rondas')
    await wrapper.find('#benchmark-form').trigger('submit')
    await flushPromises()
    expect(benchmarksApi.createBenchmark).toHaveBeenCalledWith({
      name: 'Nancy',
      description: '5 rondas',
      type: 'FOR_TIME',
    })
  })
})

describe('AdminProposalsView', () => {
  const proposal = {
    id: 4,
    userId: 5,
    name: 'Tabata',
    description: '8 rondas',
    type: 'EMOM',
    status: 'PENDING',
    createdAt: '2026-03-20T12:00:00',
  }

  it('shows authors and approves proposals for a chosen date', async () => {
    usersApi.listAllUsers.mockResolvedValue([ANA])
    proposalsApi.listProposals.mockResolvedValue(
      page([proposal, { ...proposal, id: 5, userId: 99 }]),
    )
    proposalsApi.approveProposal.mockResolvedValue({
      proposal: { ...proposal, status: 'APPROVED' },
      wod: { id: 40, name: 'Tabata', date: '2026-04-02' },
    })
    const { wrapper } = await mountView(AdminProposalsView, {
      path: '/admin/proposals',
      user: ADMIN,
    })

    expect(proposalsApi.listProposals).toHaveBeenCalledWith(
      expect.objectContaining({ status: 'PENDING' }),
    )
    const items = wrapper.findAll('.proposal-list > li')
    expect(items[0].text()).toContain('Propuesta por Ana')
    expect(items[1].text()).toContain('Usuario #99')

    await buttonByText(items[0], 'Aprobar').trigger('click')
    await wrapper.find('input[type="date"]').setValue('2026-04-02')
    await wrapper.find('#approve-form').trigger('submit')
    await flushPromises()

    expect(proposalsApi.approveProposal).toHaveBeenCalledWith(4, '2026-04-02')
    expect(useUiStore().toasts.at(-1).message).toContain('2 de abril de 2026')
  })

  it('rejects proposals and filters by status', async () => {
    usersApi.listAllUsers.mockRejectedValue(new ApiError({ status: 0, message: 'Sin conexión' }))
    proposalsApi.listProposals.mockResolvedValue(page([proposal]))
    proposalsApi.rejectProposal.mockResolvedValue({ ...proposal, status: 'REJECTED' })
    const { wrapper } = await mountView(AdminProposalsView, {
      path: '/admin/proposals',
      user: ADMIN,
    })

    await buttonByText(wrapper, 'Rechazar').trigger('click')
    await wrapper.find('.modal .btn-danger').trigger('click')
    await flushPromises()
    expect(proposalsApi.rejectProposal).toHaveBeenCalledWith(4)

    await wrapper.find('select').setValue('')
    await flushPromises()
    expect(proposalsApi.listProposals).toHaveBeenLastCalledWith(
      expect.objectContaining({ status: '' }),
    )
  })
})
