import { describe, expect, it } from 'vitest'
import { effectScope } from 'vue'
import { useOnline } from './useOnline'

function fakeWindow(onLine) {
  const target = new EventTarget()
  target.navigator = { onLine }
  return target
}

describe('useOnline', () => {
  it('follows the online and offline events', () => {
    const target = fakeWindow(true)
    const scope = effectScope()
    const online = scope.run(() => useOnline(target))
    expect(online.value).toBe(true)

    target.navigator.onLine = false
    target.dispatchEvent(new Event('offline'))
    expect(online.value).toBe(false)

    target.navigator.onLine = true
    target.dispatchEvent(new Event('online'))
    expect(online.value).toBe(true)

    scope.stop()
    target.navigator.onLine = false
    target.dispatchEvent(new Event('offline'))
    expect(online.value).toBe(true)
  })

  it('starts offline when the browser already is', () => {
    const online = effectScope().run(() => useOnline(fakeWindow(false)))
    expect(online.value).toBe(false)
  })
})
