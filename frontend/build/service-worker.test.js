// @vitest-environment node
import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { renderServiceWorker } from './serviceWorkerPlugin.js'

const TEMPLATE = readFileSync(
  fileURLToPath(new URL('./service-worker.js', import.meta.url)),
  'utf8',
)
const ORIGIN = 'http://box.test'
const PRECACHE = ['/index.html', '/assets/index-abc.js', '/assets/TimerView-def.js', '/favicon.svg']

/**
 * Cache Storage in memory: cache name -> (path -> body). A body given as { body, vary } stands for a response
 * stored with a Vary header the later request does not satisfy, as Cache Storage does: it only matches with
 * ignoreVary.
 */
function fakeCaches(initial = {}) {
  const store = new Map(
    Object.entries(initial).map(([name, entries]) => [name, new Map(Object.entries(entries))]),
  )
  const pathOf = (request) =>
    typeof request === 'string' ? request : new URL(request.url).pathname
  return {
    store,
    async open(name) {
      if (!store.has(name)) store.set(name, new Map())
      const cache = store.get(name)
      return {
        addAll: async (urls) => urls.forEach((url) => cache.set(url, `cacheado ${url}`)),
      }
    },
    keys: async () => [...store.keys()],
    delete: async (name) => store.delete(name),
    async match(request, { ignoreVary = false } = {}) {
      for (const cache of store.values()) {
        const entry = cache.get(pathOf(request))
        if (entry === undefined) continue
        if (typeof entry === 'string') return new Response(entry)
        if (!entry.vary || ignoreVary) return new Response(entry.body)
      }
      return undefined
    },
  }
}

/** Runs the service worker with fake globals and returns its event listeners. */
function loadServiceWorker({ fetch = vi.fn(), caches = fakeCaches(), version = 'v2' } = {}) {
  const listeners = {}
  const self = {
    location: { origin: ORIGIN },
    addEventListener: (type, listener) => {
      listeners[type] = listener
    },
    skipWaiting: vi.fn(async () => {}),
    clients: { claim: vi.fn(async () => {}) },
  }
  const code = renderServiceWorker(TEMPLATE, PRECACHE, version)
  // setTimeout is looked up on every call so that fake timers apply.
  new Function('self', 'caches', 'fetch', 'setTimeout', code)(self, caches, fetch, (...args) =>
    setTimeout(...args),
  )
  return { listeners, self, caches, fetch }
}

/** An install/activate event and a promise that settles with everything passed to waitUntil. */
function extendableEvent() {
  const pending = []
  return {
    event: { waitUntil: (promise) => pending.push(promise) },
    done: () => Promise.all(pending),
  }
}

/** Dispatches a fetch event; returns the promise given to respondWith, or null if the worker let it through. */
function dispatchFetch(listeners, path, { mode = 'cors', method = 'GET', origin = ORIGIN } = {}) {
  let response = null
  listeners.fetch({
    request: { url: `${origin}${path}`, mode, method },
    respondWith: (promise) => {
      response = promise
    },
  })
  return response
}

afterEach(() => {
  vi.useRealTimers()
})

describe('service worker', () => {
  it('caches the whole SPA on install and takes over at once', async () => {
    const { listeners, self, caches } = loadServiceWorker()
    const { event, done } = extendableEvent()

    listeners.install(event)
    await done()

    expect([...caches.store.get('wodtracker-v2').keys()]).toEqual(PRECACHE)
    expect(self.skipWaiting).toHaveBeenCalled()
  })

  it('deletes the caches of previous versions when it activates', async () => {
    const caches = fakeCaches({ 'wodtracker-v1': {}, 'wodtracker-v2': {}, 'otra-app': {} })
    const { listeners, self } = loadServiceWorker({ caches })
    const { event, done } = extendableEvent()

    listeners.activate(event)
    await done()

    expect([...caches.store.keys()]).toEqual(['wodtracker-v2', 'otra-app'])
    expect(self.clients.claim).toHaveBeenCalled()
  })

  it('never answers the API, Swagger UI, writes or other origins', () => {
    const { listeners } = loadServiceWorker()

    expect(dispatchFetch(listeners, '/api/wods/today')).toBeNull()
    expect(
      dispatchFetch(listeners, '/swagger/user-service/swagger-ui/index.html', { mode: 'navigate' }),
    ).toBeNull()
    expect(dispatchFetch(listeners, '/assets/index-abc.js', { method: 'POST' })).toBeNull()
    expect(
      dispatchFetch(listeners, '/assets/index-abc.js', { origin: 'https://cdn.test' }),
    ).toBeNull()
  })

  it('serves pages from the network while there is connection', async () => {
    const fetch = vi.fn(async () => new Response('página nueva'))
    const { listeners } = loadServiceWorker({
      fetch,
      caches: fakeCaches({ 'wodtracker-v2': { '/index.html': 'shell' } }),
    })

    const response = await dispatchFetch(listeners, '/timer', { mode: 'navigate' })

    expect(await response.text()).toBe('página nueva')
  })

  it('opens the cached SPA without connection', async () => {
    const fetch = vi.fn(async () => {
      throw new TypeError('Failed to fetch')
    })
    const { listeners } = loadServiceWorker({
      fetch,
      caches: fakeCaches({ 'wodtracker-v2': { '/index.html': 'shell' } }),
    })

    const response = await dispatchFetch(listeners, '/timer', { mode: 'navigate' })

    expect(await response.text()).toBe('shell')
  })

  it('opens the cached SPA when the network takes too long', async () => {
    vi.useFakeTimers()
    const fetch = vi.fn(() => new Promise(() => {}))
    const { listeners } = loadServiceWorker({
      fetch,
      caches: fakeCaches({ 'wodtracker-v2': { '/index.html': 'shell' } }),
    })

    const response = dispatchFetch(listeners, '/timer', { mode: 'navigate' })
    await vi.advanceTimersByTimeAsync(4000)

    expect(await (await response).text()).toBe('shell')
  })

  it('serves static files from the cache and the rest from the network', async () => {
    const fetch = vi.fn(async () => new Response('de la red'))
    const { listeners } = loadServiceWorker({
      fetch,
      caches: fakeCaches({ 'wodtracker-v2': { '/assets/TimerView-def.js': 'cronómetro' } }),
    })

    const cached = await dispatchFetch(listeners, '/assets/TimerView-def.js')
    expect(await cached.text()).toBe('cronómetro')
    expect(fetch).not.toHaveBeenCalled()

    const missing = await dispatchFetch(listeners, '/icons/nuevo.png')
    expect(await missing.text()).toBe('de la red')
  })

  it('opens offline even if the server cached the files with Vary: Origin', async () => {
    const fetch = vi.fn(async () => {
      throw new TypeError('Failed to fetch')
    })
    const { listeners } = loadServiceWorker({
      fetch,
      caches: fakeCaches({
        'wodtracker-v2': {
          '/index.html': { body: 'shell', vary: 'Origin' },
          '/assets/index-abc.js': { body: 'aplicación', vary: 'Origin' },
        },
      }),
    })

    const page = await dispatchFetch(listeners, '/timer', { mode: 'navigate' })
    const script = await dispatchFetch(listeners, '/assets/index-abc.js')

    expect(await page.text()).toBe('shell')
    expect(await script.text()).toBe('aplicación')
  })
})
