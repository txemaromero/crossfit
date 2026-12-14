import { defineStore } from 'pinia'
import { ref } from 'vue'
import * as resultsApi from '@/api/results'
import * as wodsApi from '@/api/wods'

/** WOD(s) of the day and the athlete's result in them. */
export const useWodsStore = defineStore('wods', () => {
  const today = ref([])
  const loading = ref(false)
  const error = ref(null)

  async function fetchToday() {
    loading.value = true
    error.value = null
    try {
      today.value = await wodsApi.getTodayWods()
    } catch (e) {
      error.value = e
    } finally {
      loading.value = false
    }
  }

  /**
   * Registers the result of the athlete in the WOD or, if they already have one, updates it.
   *
   * @param {{id: number, myResult: object|null}} wod
   * @param {string} result canonical text
   */
  async function saveResult(wod, result) {
    const saved = wod.myResult
      ? await resultsApi.updateResult(wod.myResult.id, result)
      : await resultsApi.registerResult(wod.id, result)
    const summary = { id: saved.id, result: saved.result, createdAt: saved.createdAt }
    today.value = today.value.map((item) =>
      item.id === wod.id ? { ...item, myResult: summary } : item,
    )
    return saved
  }

  /** Forgets the result of a WOD of today after deleting it elsewhere. */
  function forgetResult(wodId) {
    today.value = today.value.map((item) =>
      item.id === wodId ? { ...item, myResult: null } : item,
    )
  }

  return { today, loading, error, fetchToday, saveResult, forgetResult }
})
