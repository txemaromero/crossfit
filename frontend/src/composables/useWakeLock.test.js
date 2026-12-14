import { flushPromises } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'
import { effectScope, ref } from 'vue'
import { useWakeLock } from './useWakeLock'

/** Screen Wake Lock API in memory: every request returns a sentinel that can be released. */
function fakeWakeLock({ refuse = false } = {}) {
  const sentinels = []
  const wakeLock = {
    request: vi.fn(async (type) => {
      if (refuse) throw new DOMException('Ahorro de batería', 'NotAllowedError')
      const sentinel = new EventTarget()
      sentinel.type = type
      sentinel.released = false
      sentinel.release = vi.fn(async () => {
        sentinel.released = true
        sentinel.dispatchEvent(new Event('release'))
      })
      sentinels.push(sentinel)
      return sentinel
    }),
  }
  return { wakeLock, sentinels }
}

function fakeDocument(visibilityState = 'visible') {
  const document = new EventTarget()
  document.visibilityState = visibilityState
  return document
}

/** Runs the composable in its own effect scope, like a component would. */
function setup(active, environment) {
  const scope = effectScope()
  const result = scope.run(() => useWakeLock(active, environment))
  return { ...result, stop: () => scope.stop() }
}

describe('useWakeLock', () => {
  it('locks the screen while active and releases it when it stops', async () => {
    const { wakeLock, sentinels } = fakeWakeLock()
    const active = ref(false)
    const { supported, locked } = setup(active, {
      navigator: { wakeLock },
      document: fakeDocument(),
    })
    expect(supported).toBe(true)
    expect(wakeLock.request).not.toHaveBeenCalled()

    active.value = true
    await flushPromises()
    expect(wakeLock.request).toHaveBeenCalledWith('screen')
    expect(locked.value).toBe(true)

    active.value = false
    await flushPromises()
    expect(sentinels[0].release).toHaveBeenCalled()
    expect(locked.value).toBe(false)
  })

  it('locks again when the page becomes visible after the browser released it', async () => {
    const { wakeLock, sentinels } = fakeWakeLock()
    const document = fakeDocument()
    const { locked } = setup(ref(true), { navigator: { wakeLock }, document })
    await flushPromises()

    // The browser releases the lock when the page is hidden.
    document.visibilityState = 'hidden'
    await sentinels[0].release()
    expect(locked.value).toBe(false)
    document.dispatchEvent(new Event('visibilitychange'))
    await flushPromises()
    expect(wakeLock.request).toHaveBeenCalledTimes(1)

    document.visibilityState = 'visible'
    document.dispatchEvent(new Event('visibilitychange'))
    await flushPromises()
    expect(wakeLock.request).toHaveBeenCalledTimes(2)
    expect(locked.value).toBe(true)
  })

  it('releases a lock granted after the timer had already stopped', async () => {
    const { wakeLock, sentinels } = fakeWakeLock()
    const active = ref(true)
    const { locked } = setup(active, { navigator: { wakeLock }, document: fakeDocument() })

    active.value = false
    await flushPromises()

    expect(sentinels[0].release).toHaveBeenCalled()
    expect(locked.value).toBe(false)
  })

  it('stays unlocked when the request is refused or the API is missing', async () => {
    const refused = fakeWakeLock({ refuse: true })
    const withRefusal = setup(ref(true), {
      navigator: { wakeLock: refused.wakeLock },
      document: fakeDocument(),
    })
    await flushPromises()
    expect(withRefusal.supported).toBe(true)
    expect(withRefusal.locked.value).toBe(false)

    const withoutApi = setup(ref(true), { navigator: {}, document: fakeDocument() })
    await flushPromises()
    expect(withoutApi.supported).toBe(false)
    expect(withoutApi.locked.value).toBe(false)
  })

  it('releases the lock when the component goes away', async () => {
    const { wakeLock, sentinels } = fakeWakeLock()
    const document = fakeDocument()
    const { stop } = setup(ref(true), { navigator: { wakeLock }, document })
    await flushPromises()

    stop()
    await flushPromises()
    expect(sentinels[0].release).toHaveBeenCalled()

    document.dispatchEvent(new Event('visibilitychange'))
    await flushPromises()
    expect(wakeLock.request).toHaveBeenCalledTimes(1)
  })
})
