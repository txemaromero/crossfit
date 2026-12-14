import { onScopeDispose, ref, watch } from 'vue'

/**
 * Keeps the screen on while `active` is true (Screen Wake Lock API): the timer is used with the phone on the floor
 * of the box. The browser releases the lock when the page is hidden, so it is requested again when the page becomes
 * visible. When the API is missing or the request is refused (battery saver...), the screen simply follows the
 * device settings.
 *
 * @param {import('vue').Ref<boolean>} active
 * @param {{navigator?: Navigator, document?: Document}} environment injectable for tests
 * @returns {{supported: boolean, locked: import('vue').Ref<boolean>}}
 */
export function useWakeLock(
  active,
  { navigator = globalThis.navigator, document = globalThis.document } = {},
) {
  const supported = Boolean(navigator?.wakeLock)
  const locked = ref(false)
  let sentinel = null
  let requesting = false

  async function acquire() {
    if (!supported || sentinel || requesting || document?.visibilityState === 'hidden') return
    requesting = true
    try {
      const lock = await navigator.wakeLock.request('screen')
      if (!active.value) {
        // Stopped while the request was in flight.
        await lock.release()
        return
      }
      sentinel = lock
      locked.value = true
      lock.addEventListener('release', () => {
        if (sentinel === lock) {
          sentinel = null
          locked.value = false
        }
      })
    } catch {
      locked.value = false
    } finally {
      requesting = false
    }
  }

  async function release() {
    const lock = sentinel
    sentinel = null
    locked.value = false
    if (lock) {
      await lock.release().catch(() => {})
    }
  }

  function onVisibilityChange() {
    if (active.value && document.visibilityState === 'visible') acquire()
  }

  watch(active, (isActive) => (isActive ? acquire() : release()), { immediate: true })
  document?.addEventListener('visibilitychange', onVisibilityChange)
  onScopeDispose(() => {
    document?.removeEventListener('visibilitychange', onVisibilityChange)
    release()
  })

  return { supported, locked }
}
