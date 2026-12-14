import { ref, shallowRef } from 'vue'

/**
 * Loading, error and data state of an asynchronous call. Only the latest call updates the state, so a slow
 * response cannot overwrite a newer one. `run` never throws: the error is exposed in `error`.
 *
 * @param {(...args) => Promise<any>} fn
 * @param {{immediate?: boolean, initialData?: any}} options
 */
export function useAsync(fn, { immediate = false, initialData = null } = {}) {
  const data = shallowRef(initialData)
  const loading = ref(false)
  const error = shallowRef(null)
  let lastCall = 0

  async function run(...args) {
    const call = ++lastCall
    loading.value = true
    error.value = null
    try {
      const result = await fn(...args)
      if (call === lastCall) {
        data.value = result
      }
      return result
    } catch (e) {
      if (call === lastCall) {
        error.value = e
      }
      return undefined
    } finally {
      if (call === lastCall) {
        loading.value = false
      }
    }
  }

  if (immediate) {
    run()
  }

  return { data, loading, error, run }
}
