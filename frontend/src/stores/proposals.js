import { defineStore } from 'pinia'
import { ref } from 'vue'
import * as proposalsApi from '@/api/proposals'

/** WOD proposals of the athlete. */
export const useProposalsStore = defineStore('proposals', () => {
  const mine = ref([])
  const loading = ref(false)
  const error = ref(null)

  async function fetchMine() {
    loading.value = true
    error.value = null
    try {
      mine.value = await proposalsApi.listMyProposals()
    } catch (e) {
      error.value = e
    } finally {
      loading.value = false
    }
  }

  /** @param {{name, description, type}} payload */
  async function submit(payload) {
    const created = await proposalsApi.createProposal(payload)
    mine.value = [created, ...mine.value]
    return created
  }

  return { mine, loading, error, fetchMine, submit }
})
