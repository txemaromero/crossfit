import { onScopeDispose, ref } from 'vue'

/**
 * Whether the browser has a network connection (`navigator.onLine` and its online/offline events).
 *
 * @param {Window} target injectable for tests
 */
export function useOnline(target = globalThis.window) {
  const online = ref(target?.navigator?.onLine ?? true)
  const update = () => {
    online.value = target.navigator.onLine
  }
  target?.addEventListener('online', update)
  target?.addEventListener('offline', update)
  onScopeDispose(() => {
    target?.removeEventListener('online', update)
    target?.removeEventListener('offline', update)
  })
  return online
}
