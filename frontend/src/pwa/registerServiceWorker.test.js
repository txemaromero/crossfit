import { flushPromises } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { registerServiceWorker } from './registerServiceWorker'

function fakeWindow(register) {
  const target = new EventTarget()
  target.navigator = register ? { serviceWorker: { register } } : {}
  return target
}

afterEach(() => {
  vi.restoreAllMocks()
})

describe('registerServiceWorker', () => {
  it('registers /sw.js once the page has loaded, in production', async () => {
    const register = vi.fn().mockResolvedValue({})
    const target = fakeWindow(register)

    expect(registerServiceWorker({ production: true, target })).toBe(true)
    expect(register).not.toHaveBeenCalled()

    target.dispatchEvent(new Event('load'))
    expect(register).toHaveBeenCalledWith('/sw.js')
  })

  it('does nothing in development or without service workers', () => {
    const register = vi.fn()

    expect(registerServiceWorker({ production: false, target: fakeWindow(register) })).toBe(false)
    expect(registerServiceWorker({ production: true, target: fakeWindow(null) })).toBe(false)
    expect(registerServiceWorker({ production: true, target: undefined })).toBe(false)
    expect(register).not.toHaveBeenCalled()
  })

  it('only logs a failed registration: the app keeps working online', async () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => {})
    const target = fakeWindow(vi.fn().mockRejectedValue(new Error('SecurityError')))

    registerServiceWorker({ production: true, target })
    target.dispatchEvent(new Event('load'))
    await flushPromises()

    expect(warn).toHaveBeenCalledWith(
      'No se ha podido registrar el service worker',
      expect.any(Error),
    )
  })
})
