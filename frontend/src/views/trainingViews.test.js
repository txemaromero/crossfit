import { flushPromises } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'
import * as benchmarksApi from '@/api/benchmarks'
import * as prsApi from '@/api/prs'
import * as statsApi from '@/api/stats'
import { useUiStore } from '@/stores/ui'
import { buttonByText, mountView } from '@/test/mountView'
import BenchmarkDetailView from './BenchmarkDetailView.vue'
import BenchmarksView from './BenchmarksView.vue'
import PersonalRecordsView from './PersonalRecordsView.vue'
import StatsView from './StatsView.vue'
import TimerView from './TimerView.vue'

vi.mock('@/api/benchmarks', () => ({
  listBenchmarks: vi.fn(),
  getBenchmark: vi.fn(),
  listMyBenchmarkResults: vi.fn(),
  registerBenchmarkResult: vi.fn(),
  deleteBenchmarkResult: vi.fn(),
}))
vi.mock('@/api/prs', () => ({
  listExercises: vi.fn(),
  listMyBestRecords: vi.fn(),
  listMyRecords: vi.fn(),
  createRecord: vi.fn(),
  deleteRecord: vi.fn(),
}))
vi.mock('@/api/stats', () => ({ getMyStats: vi.fn() }))
vi.mock('@/utils/beep', () => ({ beep: vi.fn() }))

const FRAN = {
  id: 1,
  name: 'Fran',
  description: '21-15-9 Thrusters y Pull-ups',
  type: 'FOR_TIME',
  createdAt: '2026-01-01T00:00:00',
  myBest: { resultId: 11, result: '04:50', score: 290, createdAt: '2026-03-15T19:30:00' },
}
const RESULTS = [
  { id: 10, result: '05:30', score: 330, createdAt: '2026-03-01T19:30:00' },
  { id: 11, result: '04:50', score: 290, createdAt: '2026-03-15T19:30:00' },
]

afterEach(() => {
  document.body.innerHTML = ''
  vi.useRealTimers()
})

describe('BenchmarksView', () => {
  it('shows each benchmark with my best mark', async () => {
    benchmarksApi.listBenchmarks.mockResolvedValue([
      FRAN,
      { ...FRAN, id: 2, name: 'Cindy', type: 'AMRAP', myBest: null },
    ])

    const { wrapper } = await mountView(BenchmarksView, { path: '/benchmarks' })

    const cards = wrapper.findAll('.benchmark-card')
    expect(cards).toHaveLength(2)
    expect(cards[0].text()).toContain('04:50')
    expect(cards[1].text()).toContain('Sin marcas todavía')
  })
})

describe('BenchmarkDetailView', () => {
  it('shows the evolution and registers new results', async () => {
    benchmarksApi.getBenchmark.mockResolvedValue(FRAN)
    benchmarksApi.listMyBenchmarkResults.mockResolvedValue(RESULTS)
    benchmarksApi.registerBenchmarkResult.mockResolvedValue({
      id: 12,
      result: '04:40',
      score: 280,
      createdAt: '2026-03-20T19:30:00',
    })

    const { wrapper } = await mountView(BenchmarkDetailView, {
      path: '/benchmarks/1',
      props: { id: 1 },
    })

    expect(wrapper.find('h1').text()).toBe('Fran')
    expect(wrapper.find('progress-chart-stub').attributes('kind')).toBe('FOR_TIME')
    const rows = wrapper.findAll('tbody tr')
    expect(rows[0].text()).toContain('04:50')
    expect(rows[0].text()).toContain('Mejor marca')

    await wrapper.find('input[name="minutes"]').setValue('4')
    await wrapper.find('input[name="seconds"]').setValue('40')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(benchmarksApi.registerBenchmarkResult).toHaveBeenCalledWith(1, '04:40')
    expect(benchmarksApi.listMyBenchmarkResults).toHaveBeenCalledTimes(2)
    expect(wrapper.find('input[name="minutes"]').element.value).toBe('')
    expect(useUiStore().toasts).toMatchObject([
      { type: 'record', message: '¡Nuevo PR en Fran! 04:40 (antes, 04:50)' },
    ])
  })

  it('registers a result that does not beat the best mark without a PR notice', async () => {
    benchmarksApi.getBenchmark.mockResolvedValue(FRAN)
    benchmarksApi.listMyBenchmarkResults.mockResolvedValue(RESULTS)
    benchmarksApi.registerBenchmarkResult.mockResolvedValue({ id: 12, result: '05:10', score: 310 })

    const { wrapper } = await mountView(BenchmarkDetailView, {
      path: '/benchmarks/1',
      props: { id: 1 },
    })
    await wrapper.find('input[name="minutes"]').setValue('5')
    await wrapper.find('input[name="seconds"]').setValue('10')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(useUiStore().toasts).toMatchObject([
      { type: 'success', message: 'Resultado registrado' },
    ])
  })

  it('asks for two results before drawing the chart and deletes results', async () => {
    benchmarksApi.getBenchmark.mockResolvedValue({ ...FRAN, myBest: null })
    benchmarksApi.listMyBenchmarkResults.mockResolvedValueOnce([RESULTS[0]]).mockResolvedValue([])
    benchmarksApi.deleteBenchmarkResult.mockResolvedValue(undefined)

    const { wrapper } = await mountView(BenchmarkDetailView, {
      path: '/benchmarks/1',
      props: { id: 1 },
    })
    expect(wrapper.text()).toContain('Registra al menos dos resultados')
    expect(wrapper.find('progress-chart-stub').exists()).toBe(false)

    await buttonByText(wrapper, 'Eliminar').trigger('click')
    await wrapper.find('.modal .btn-danger').trigger('click')
    await flushPromises()

    expect(benchmarksApi.deleteBenchmarkResult).toHaveBeenCalledWith(10)
    expect(wrapper.text()).toContain('Aún no has registrado ningún resultado')
  })
})

describe('PersonalRecordsView', () => {
  it('shows the best lifts, the evolution and registers new marks', async () => {
    prsApi.listExercises.mockResolvedValue(['BACK_SQUAT', 'DEADLIFT'])
    prsApi.listMyBestRecords.mockResolvedValue([
      { id: 3, exercise: 'DEADLIFT', weight: 150, createdAt: '2026-03-10T19:30:00' },
    ])
    prsApi.listMyRecords.mockResolvedValue([
      { id: 2, exercise: 'DEADLIFT', weight: 140, createdAt: '2026-03-01T19:30:00' },
      { id: 3, exercise: 'DEADLIFT', weight: 150, createdAt: '2026-03-10T19:30:00' },
    ])
    prsApi.createRecord.mockResolvedValue({ id: 4 })

    const { wrapper } = await mountView(PersonalRecordsView, { path: '/prs' })

    expect(prsApi.listMyRecords).toHaveBeenCalledWith('DEADLIFT')
    expect(wrapper.find('.best-list').text()).toContain('Peso muerto')
    expect(wrapper.find('.best-list').text()).toContain('150 kg')
    expect(wrapper.find('progress-chart-stub').attributes('kind')).toBe('weight')
    const rows = wrapper.findAll('.records-table tbody tr')
    expect(rows[0].text()).toContain('Mejor marca')
    expect(rows[1].text()).not.toContain('Mejor marca')
    expect(wrapper.find('input[name="one-rep-max"]').element.value).toBe('150')
    expect(wrapper.find('.calculator').text()).toContain('112.5 kg')

    await wrapper.find('input[name="weight"]').setValue('155,5')
    await buttonByText(wrapper, 'Registrar marca').trigger('submit')
    await flushPromises()

    expect(prsApi.createRecord).toHaveBeenCalledWith({ exercise: 'DEADLIFT', weight: 155.5 })
    expect(prsApi.listMyRecords).toHaveBeenCalledTimes(2)
    expect(useUiStore().toasts).toMatchObject([
      { type: 'record', message: '¡Nuevo PR en Peso muerto! 155.5 kg (+5.5 kg)' },
    ])
  })

  it('registers a lift below the best one, or the first one, without a PR notice', async () => {
    prsApi.listExercises.mockResolvedValue(['BACK_SQUAT', 'DEADLIFT'])
    prsApi.listMyBestRecords.mockResolvedValue([
      { id: 3, exercise: 'DEADLIFT', weight: 150, createdAt: '2026-03-10T19:30:00' },
    ])
    prsApi.listMyRecords.mockResolvedValue([])
    prsApi.createRecord.mockResolvedValue({ id: 4 })

    const { wrapper } = await mountView(PersonalRecordsView, { path: '/prs' })
    const ui = useUiStore()

    await wrapper.find('input[name="weight"]').setValue('140')
    await buttonByText(wrapper, 'Registrar marca').trigger('submit')
    await flushPromises()
    expect(ui.toasts.at(-1)).toMatchObject({
      type: 'success',
      message: 'Marca registrada en Peso muerto',
    })

    await wrapper.find('select[name="exercise"]').setValue('BACK_SQUAT')
    await wrapper.find('input[name="weight"]').setValue('100')
    await buttonByText(wrapper, 'Registrar marca').trigger('submit')
    await flushPromises()
    expect(ui.toasts.at(-1)).toMatchObject({
      type: 'success',
      message: 'Primera marca en Sentadilla trasera: 100 kg',
    })
  })

  it('validates the weight and switches exercise', async () => {
    prsApi.listExercises.mockResolvedValue(['BACK_SQUAT', 'DEADLIFT'])
    prsApi.listMyBestRecords.mockResolvedValue([])
    prsApi.listMyRecords.mockResolvedValue([])

    const { wrapper } = await mountView(PersonalRecordsView, { path: '/prs' })
    expect(wrapper.text()).toContain('Aún no has registrado ninguna marca')

    await buttonByText(wrapper, 'Registrar marca').trigger('submit')
    expect(wrapper.text()).toContain('El peso es obligatorio')
    expect(prsApi.createRecord).not.toHaveBeenCalled()

    await wrapper.find('select[name="evolution-exercise"]').setValue('DEADLIFT')
    await flushPromises()
    expect(prsApi.listMyRecords).toHaveBeenLastCalledWith('DEADLIFT')
    expect(wrapper.text()).toContain('Sin marcas en este ejercicio')
  })
})

describe('StatsView', () => {
  it('shows totals, weekly activity and the last result', async () => {
    statsApi.getMyStats.mockResolvedValue({
      totals: { wodsCompleted: 11, benchmarkResults: 9, personalRecords: 15 },
      weeklyActivity: [{ weekStart: '2026-03-16', wods: 2, benchmarks: 1, personalRecords: 0 }],
      lastResult: {
        kind: 'BENCHMARK',
        referenceId: 7,
        name: 'Cindy',
        type: 'AMRAP',
        result: '18+10',
        createdAt: '2026-03-20T19:30:00',
      },
    })

    const { wrapper } = await mountView(StatsView, { path: '/stats' })

    expect(wrapper.findAll('.stat-value').map((tile) => tile.text())).toEqual([
      '11',
      '9',
      '15',
      '18+10',
    ])
    expect(wrapper.find('activity-chart-stub').exists()).toBe(true)
    expect(wrapper.text()).toContain('Cindy')
  })

  it('handles athletes without results', async () => {
    statsApi.getMyStats.mockResolvedValue({
      totals: { wodsCompleted: 0, benchmarkResults: 0, personalRecords: 0 },
      weeklyActivity: [],
      lastResult: null,
    })

    const { wrapper } = await mountView(StatsView, { path: '/stats' })

    expect(wrapper.text()).toContain('Todavía no has registrado ningún resultado')
  })
})

describe('TimerView', () => {
  it('starts the countdown, pauses and resets', async () => {
    vi.useFakeTimers()
    const { wrapper } = await mountView(TimerView, { path: '/timer' })

    await buttonByText(wrapper, 'Iniciar').trigger('click')
    expect(wrapper.find('.clock__status').text()).toBe('Preparados…')
    expect(wrapper.find('.clock__value').text()).toBe('10')
    expect(buttonByText(wrapper, 'EMOM').attributes('disabled')).toBeDefined()

    vi.advanceTimersByTime(12_000)
    await wrapper.vm.$nextTick()
    expect(wrapper.find('.clock__value').text()).toBe('00:02')

    await buttonByText(wrapper, 'Pausar').trigger('click')
    expect(wrapper.find('.clock__status').text()).toBe('En pausa')
    await buttonByText(wrapper, 'Reiniciar').trigger('click')
    expect(wrapper.find('.clock__status').text()).toBe('Listo')
    // jsdom has no Screen Wake Lock API.
    expect(wrapper.find('.screen-status').text()).toContain('desactiva el bloqueo automático')
  })

  it('keeps the screen on from the countdown until the timer is reset', async () => {
    const sentinel = Object.assign(new EventTarget(), { release: vi.fn(async () => {}) })
    const wakeLock = { request: vi.fn().mockResolvedValue(sentinel) }
    Object.defineProperty(navigator, 'wakeLock', { value: wakeLock, configurable: true })
    try {
      const { wrapper } = await mountView(TimerView, { path: '/timer' })
      expect(wrapper.find('.screen-status').text()).toContain('se mantendrá encendida')

      await buttonByText(wrapper, 'Iniciar').trigger('click')
      await flushPromises()
      expect(wakeLock.request).toHaveBeenCalledWith('screen')
      expect(wrapper.find('.screen-status').text()).toContain('Pantalla encendida')

      await buttonByText(wrapper, 'Pausar').trigger('click')
      await flushPromises()
      expect(sentinel.release).not.toHaveBeenCalled()

      await buttonByText(wrapper, 'Reiniciar').trigger('click')
      await flushPromises()
      expect(sentinel.release).toHaveBeenCalled()
    } finally {
      delete navigator.wakeLock
    }
  })

  it('configures an EMOM', async () => {
    const { wrapper } = await mountView(TimerView, { path: '/timer' })

    await buttonByText(wrapper, 'EMOM').trigger('click')
    const minutes = wrapper.find('.minutes-input')
    await minutes.setValue('5')
    await minutes.trigger('change')

    expect(wrapper.find('.clock__value').text()).toBe('01:00')
    expect(wrapper.text()).toContain('Un intervalo por minuto')
  })
})
