import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import * as benchmarksApi from '@/api/benchmarks'
import * as proposalsApi from '@/api/proposals'
import * as prsApi from '@/api/prs'
import * as resultsApi from '@/api/results'
import * as wodsApi from '@/api/wods'
import { useBenchmarksStore } from './benchmarks'
import { useProposalsStore } from './proposals'
import { usePrsStore } from './prs'
import { TOAST_TIMEOUT_MS, useUiStore } from './ui'
import { useWodsStore } from './wods'

vi.mock('@/api/wods', () => ({ getTodayWods: vi.fn() }))
vi.mock('@/api/results', () => ({ registerResult: vi.fn(), updateResult: vi.fn() }))
vi.mock('@/api/benchmarks', () => ({ listBenchmarks: vi.fn() }))
vi.mock('@/api/prs', () => ({
  listExercises: vi.fn(),
  listMyBestRecords: vi.fn(),
  createRecord: vi.fn(),
  deleteRecord: vi.fn(),
}))
vi.mock('@/api/proposals', () => ({ listMyProposals: vi.fn(), createProposal: vi.fn() }))

const FRAN = { id: 1, name: 'Fran', type: 'FOR_TIME', date: '2026-03-21', myResult: null }
const CINDY = { id: 2, name: 'Cindy', type: 'AMRAP', date: '2026-03-21', myResult: null }

describe('stores', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  describe('ui', () => {
    it('shows toasts that disappear by themselves', () => {
      vi.useFakeTimers()
      const ui = useUiStore()

      ui.success('Guardado')
      const errorId = ui.error('Algo falló')
      const recordId = ui.record('¡Nuevo PR!')

      expect(ui.toasts.map((toast) => toast.type)).toEqual(['success', 'error', 'record'])
      vi.advanceTimersByTime(TOAST_TIMEOUT_MS)
      expect(ui.toasts.map((toast) => toast.id)).toEqual([errorId, recordId])
      vi.advanceTimersByTime(TOAST_TIMEOUT_MS)
      expect(ui.toasts).toEqual([])
    })

    it('dismisses toasts on demand and keeps sticky ones', () => {
      const ui = useUiStore()
      const id = ui.notify('Aviso', 'info', 0)

      expect(ui.toasts).toHaveLength(1)
      ui.dismiss(id)
      expect(ui.toasts).toHaveLength(0)
    })
  })

  describe('wods', () => {
    it('loads the WODs of today', async () => {
      wodsApi.getTodayWods.mockResolvedValue([FRAN])
      const store = useWodsStore()

      await store.fetchToday()

      expect(store.today).toEqual([FRAN])
      expect(store.loading).toBe(false)
      expect(store.error).toBeNull()
    })

    it('keeps the error of a failed load', async () => {
      wodsApi.getTodayWods.mockRejectedValue(new Error('Sin conexión'))
      const store = useWodsStore()

      await store.fetchToday()

      expect(store.error.message).toBe('Sin conexión')
      expect(store.loading).toBe(false)
    })

    it('registers a first result and remembers it', async () => {
      wodsApi.getTodayWods.mockResolvedValue([FRAN, CINDY])
      resultsApi.registerResult.mockResolvedValue({
        id: 9,
        result: '04:05',
        createdAt: '2026-03-21T10:00:00',
      })
      const store = useWodsStore()
      await store.fetchToday()

      await store.saveResult(FRAN, '04:05')

      expect(resultsApi.registerResult).toHaveBeenCalledWith(1, '04:05')
      expect(store.today[0].myResult).toEqual({
        id: 9,
        result: '04:05',
        createdAt: '2026-03-21T10:00:00',
      })
      expect(store.today[1].myResult).toBeNull()
    })

    it('updates an existing result and can forget it', async () => {
      const withResult = { ...FRAN, myResult: { id: 9, result: '04:05' } }
      wodsApi.getTodayWods.mockResolvedValue([withResult])
      resultsApi.updateResult.mockResolvedValue({
        id: 9,
        result: '03:59',
        createdAt: '2026-03-21T10:00:00',
      })
      const store = useWodsStore()
      await store.fetchToday()

      await store.saveResult(withResult, '03:59')
      expect(resultsApi.updateResult).toHaveBeenCalledWith(9, '03:59')
      expect(store.today[0].myResult.result).toBe('03:59')

      store.forgetResult(1)
      expect(store.today[0].myResult).toBeNull()
    })
  })

  describe('benchmarks', () => {
    it('loads the catalogue and its errors', async () => {
      benchmarksApi.listBenchmarks.mockResolvedValueOnce([{ id: 1, name: 'Fran' }])
      const store = useBenchmarksStore()

      await store.fetchAll()
      expect(store.items).toHaveLength(1)

      benchmarksApi.listBenchmarks.mockRejectedValueOnce(new Error('caído'))
      await store.fetchAll()
      expect(store.error.message).toBe('caído')
    })
  })

  describe('prs', () => {
    const best = [{ id: 3, exercise: 'BACK_SQUAT', weight: 120 }]

    it('loads exercises once and the best lifts', async () => {
      prsApi.listExercises.mockResolvedValue(['BACK_SQUAT', 'DEADLIFT'])
      prsApi.listMyBestRecords.mockResolvedValue(best)
      const store = usePrsStore()

      await store.fetchBest()
      await store.fetchBest()

      expect(store.exercises).toEqual(['BACK_SQUAT', 'DEADLIFT'])
      expect(store.best).toEqual(best)
      expect(prsApi.listExercises).toHaveBeenCalledOnce()
    })

    it('refreshes the best lifts after adding or removing a record', async () => {
      prsApi.createRecord.mockResolvedValue({ id: 4 })
      prsApi.listMyBestRecords.mockResolvedValue(best)
      const store = usePrsStore()

      await expect(store.addRecord({ exercise: 'BACK_SQUAT', weight: 120 })).resolves.toEqual({
        id: 4,
      })
      await store.removeRecord(4)

      expect(prsApi.deleteRecord).toHaveBeenCalledWith(4)
      expect(prsApi.listMyBestRecords).toHaveBeenCalledTimes(2)
    })

    it('keeps the error of a failed load', async () => {
      prsApi.listExercises.mockRejectedValue(new Error('caído'))
      prsApi.listMyBestRecords.mockResolvedValue([])
      const store = usePrsStore()

      await store.fetchBest()

      expect(store.error.message).toBe('caído')
    })
  })

  describe('proposals', () => {
    it('lists my proposals and adds new ones first', async () => {
      proposalsApi.listMyProposals.mockResolvedValue([{ id: 1, status: 'REJECTED' }])
      proposalsApi.createProposal.mockResolvedValue({ id: 2, status: 'PENDING' })
      const store = useProposalsStore()

      await store.fetchMine()
      await store.submit({ name: 'Tabata', description: '8 rondas', type: 'EMOM' })

      expect(store.mine.map((proposal) => proposal.id)).toEqual([2, 1])
    })

    it('keeps the error of a failed load', async () => {
      proposalsApi.listMyProposals.mockRejectedValue(new Error('caído'))
      const store = useProposalsStore()

      await store.fetchMine()

      expect(store.error.message).toBe('caído')
    })
  })
})
