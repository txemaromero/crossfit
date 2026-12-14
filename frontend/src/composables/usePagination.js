import { computed, ref } from 'vue'

/**
 * Page state for the paginated endpoints (`page` is zero-based, as in the API).
 *
 * @param {{size?: number, sort?: string}} options
 */
export function usePagination({ size = 20, sort } = {}) {
  const page = ref(0)
  const totalPages = ref(0)
  const totalElements = ref(0)

  const params = computed(() => ({ page: page.value, size, ...(sort ? { sort } : {}) }))

  /**
   * Stores the metadata of a PageResponse. If the current page no longer exists (e.g. its last item was deleted),
   * it moves to the last page, which a watcher on `page` reloads.
   */
  function update(response) {
    totalPages.value = response?.totalPages ?? 0
    totalElements.value = response?.totalElements ?? 0
    if (totalPages.value > 0 && page.value >= totalPages.value) {
      page.value = totalPages.value - 1
    }
  }

  function setPage(value) {
    page.value = Math.max(0, value)
  }

  /** Goes back to the first page; returns false when it already was there (so the caller reloads by itself). */
  function reset() {
    const changed = page.value !== 0
    page.value = 0
    return changed
  }

  return { page, totalPages, totalElements, params, update, setPage, reset }
}
