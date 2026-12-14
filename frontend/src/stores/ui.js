import { defineStore } from 'pinia'
import { ref } from 'vue'

export const TOAST_TIMEOUT_MS = 4500

/** Toast notifications shown in the corner of the screen. */
export const useUiStore = defineStore('ui', () => {
  const toasts = ref([])
  let nextId = 1

  /**
   * @param {string} message
   * @param {'success'|'error'|'info'|'record'} type
   * @returns {number} id of the toast
   */
  function notify(message, type = 'info', timeoutMs = TOAST_TIMEOUT_MS) {
    const id = nextId++
    toasts.value.push({ id, message, type })
    if (timeoutMs > 0) {
      setTimeout(() => dismiss(id), timeoutMs)
    }
    return id
  }

  function success(message) {
    return notify(message, 'success')
  }

  function error(message) {
    return notify(message, 'error', TOAST_TIMEOUT_MS * 2)
  }

  /** New personal record: stays twice as long as a normal notice. */
  function record(message) {
    return notify(message, 'record', TOAST_TIMEOUT_MS * 2)
  }

  function dismiss(id) {
    toasts.value = toasts.value.filter((toast) => toast.id !== id)
  }

  return { toasts, notify, success, error, record, dismiss }
})
