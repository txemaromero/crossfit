import { defineStore } from 'pinia'
import { ref } from 'vue'
import * as prsApi from '@/api/prs'

/** Personal records: available exercises and the best lift per exercise. */
export const usePrsStore = defineStore('prs', () => {
  const exercises = ref([])
  const best = ref([])
  const loading = ref(false)
  const error = ref(null)

  async function fetchExercises() {
    if (exercises.value.length === 0) {
      exercises.value = await prsApi.listExercises()
    }
    return exercises.value
  }

  async function fetchBest() {
    loading.value = true
    error.value = null
    try {
      const [, bestRecords] = await Promise.all([fetchExercises(), prsApi.listMyBestRecords()])
      best.value = bestRecords
    } catch (e) {
      error.value = e
    } finally {
      loading.value = false
    }
  }

  /** @param {{exercise: string, weight: number}} payload */
  async function addRecord(payload) {
    const created = await prsApi.createRecord(payload)
    best.value = await prsApi.listMyBestRecords()
    return created
  }

  async function removeRecord(id) {
    await prsApi.deleteRecord(id)
    best.value = await prsApi.listMyBestRecords()
  }

  return {
    exercises,
    best,
    loading,
    error,
    fetchExercises,
    fetchBest,
    addRecord,
    removeRecord,
  }
})
