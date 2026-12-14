import { defineStore } from 'pinia'
import { ref } from 'vue'
import * as benchmarksApi from '@/api/benchmarks'

/** Benchmark catalogue with the athlete's best mark in each one. */
export const useBenchmarksStore = defineStore('benchmarks', () => {
  const items = ref([])
  const loading = ref(false)
  const error = ref(null)

  async function fetchAll() {
    loading.value = true
    error.value = null
    try {
      items.value = await benchmarksApi.listBenchmarks()
    } catch (e) {
      error.value = e
    } finally {
      loading.value = false
    }
  }

  return { items, loading, error, fetchAll }
})
