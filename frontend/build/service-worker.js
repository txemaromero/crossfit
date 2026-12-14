/*
 * crossfit service worker: the SPA opens without a connection, so the timer works in a box with no coverage.
 * The build (build/serviceWorkerPlugin.js) writes it to /sw.js and fills in VERSION and PRECACHE.
 *
 *  - install: caches the whole SPA (every view, the timer included) in a cache of this version;
 *  - activate: deletes the caches of previous versions;
 *  - pages: network first, so a new deployment is seen at once; without network, or when it takes longer than
 *    NAVIGATION_TIMEOUT_MS (weak coverage), the cached SPA, whose router opens the requested page;
 *  - static files: from the cache (their names carry a hash of their content), otherwise from the network;
 *  - /api and /swagger: always the network. Data are never served from a cache.
 */
const VERSION = '__WODTRACKER_VERSION__'
const PRECACHE = ['__WODTRACKER_PRECACHE__']

const CACHE_PREFIX = 'wodtracker-'
const CACHE = `${CACHE_PREFIX}${VERSION}`
const SHELL = '/index.html'
const NAVIGATION_TIMEOUT_MS = 4000
const NETWORK_ONLY = ['/api/', '/swagger/']
// A server or CDN may answer with "Vary: Origin": the copy cached on install (a request without Origin) would then
// not match the page's requests for its module scripts and stylesheets (crossorigin, with Origin), and the SPA would
// not open offline. Every cached file is the same for any request (static, same origin, hashed names).
const MATCH_OPTIONS = { ignoreVary: true }

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches
      .open(CACHE)
      .then((cache) => cache.addAll(PRECACHE))
      .then(() => self.skipWaiting()),
  )
})

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((keys) =>
        Promise.all(
          keys
            .filter((key) => key.startsWith(CACHE_PREFIX) && key !== CACHE)
            .map((key) => caches.delete(key)),
        ),
      )
      .then(() => self.clients.claim()),
  )
})

self.addEventListener('fetch', (event) => {
  const { request } = event
  const url = new URL(request.url)
  if (request.method !== 'GET' || url.origin !== self.location.origin) return
  if (NETWORK_ONLY.some((prefix) => url.pathname.startsWith(prefix))) return
  event.respondWith(request.mode === 'navigate' ? page(request) : staticFile(request))
})

async function page(request) {
  const timeout = new Promise((resolve) => setTimeout(resolve, NAVIGATION_TIMEOUT_MS, null))
  try {
    const response = await Promise.race([fetch(request), timeout])
    if (response) return response
  } catch {
    // No connection: the cached SPA below.
  }
  return (await caches.match(SHELL, MATCH_OPTIONS)) ?? Response.error()
}

async function staticFile(request) {
  return (await caches.match(request, MATCH_OPTIONS)) ?? fetch(request)
}
