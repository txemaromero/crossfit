#!/usr/bin/env node
// Checks in a real browser (headless Chrome, through the DevTools Protocol) that crossfit works as a PWA: the
// service worker caches the whole SPA and the timer opens and runs with the server down. Two phases that share the
// Chrome profile, so the server can be stopped in between:
//
//   node scripts/pwa-offline-check.mjs online    # stack up: logs in, opens the timer, waits for the cache
//   node scripts/pwa-offline-check.mjs offline   # frontend stopped: the timer must open from the cache and run
//
// Environment: BASE_URL (http://localhost:8080), CHROME_BIN (google-chrome), PWA_PROFILE_DIR (Chrome profile shared
// by both phases), ADMIN_EMAIL and ADMIN_PASSWORD (environment or .env). Needs Node 22+ (global WebSocket).
import { spawn } from 'node:child_process'
import { existsSync, mkdirSync, readFileSync, rmSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'

const phase = process.argv[2]
if (!['online', 'offline'].includes(phase)) {
  console.error('Uso: node scripts/pwa-offline-check.mjs online|offline')
  process.exit(2)
}

/** KEY=value from .env, without evaluating it (same rule as smoke-test.sh). */
function envValue(key) {
  const file = join(dirname(fileURLToPath(import.meta.url)), '..', '.env')
  if (!existsSync(file)) return undefined
  const line = readFileSync(file, 'utf8')
    .split(/\r?\n/)
    .filter((entry) => entry.startsWith(`${key}=`))
    .at(-1)
  return line?.slice(key.length + 1)
}

const BASE_URL = (process.env.BASE_URL ?? 'http://localhost:8080').replace(/\/$/, '')
const CHROME_BIN = process.env.CHROME_BIN ?? 'google-chrome'
const PROFILE_DIR = process.env.PWA_PROFILE_DIR ?? join(tmpdir(), 'wodtracker-pwa-profile')
const DEBUG_PORT = Number(process.env.DEBUG_PORT ?? 9335)
const ADMIN_EMAIL = process.env.ADMIN_EMAIL ?? envValue('ADMIN_EMAIL')
const ADMIN_PASSWORD = process.env.ADMIN_PASSWORD ?? envValue('ADMIN_PASSWORD')

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms))
const ok = (message) => console.log(`  ✔ ${message}`)

class CheckError extends Error {}
const fail = (message) => {
  throw new CheckError(message)
}

// ---- Chrome and the DevTools Protocol ---------------------------------------------------------------------
// The online phase starts from an empty profile (no session, service worker or cache from an earlier run). Deleting
// the folder is deterministic; clearing the origin through the protocol finished asynchronously and could unregister
// the service worker the page had just installed.
if (phase === 'online') rmSync(PROFILE_DIR, { recursive: true, force: true })
mkdirSync(PROFILE_DIR, { recursive: true })
const chrome = spawn(
  CHROME_BIN,
  [
    '--headless=new',
    '--no-sandbox',
    '--disable-gpu',
    '--no-first-run',
    '--no-default-browser-check',
    `--remote-debugging-port=${DEBUG_PORT}`,
    `--user-data-dir=${PROFILE_DIR}`,
    'about:blank',
  ],
  { stdio: 'ignore' },
)

async function pageWebSocketUrl() {
  for (let attempt = 0; attempt < 100; attempt++) {
    try {
      const targets = await (await fetch(`http://127.0.0.1:${DEBUG_PORT}/json/list`)).json()
      const page = targets.find((target) => target.type === 'page')
      if (page) return page.webSocketDebuggerUrl
    } catch {
      // Chrome is still starting.
    }
    await sleep(100)
  }
  fail('Chrome no ha arrancado')
}

const ws = new WebSocket(await pageWebSocketUrl())
await new Promise((resolve) => ws.addEventListener('open', resolve, { once: true }))
let sequence = 0
const pending = new Map()
const cspViolations = []
const exceptions = []
ws.addEventListener('message', ({ data }) => {
  const message = JSON.parse(data)
  if (message.id && pending.has(message.id)) {
    pending.get(message.id)(message)
    pending.delete(message.id)
  } else if (message.method === 'Log.entryAdded') {
    if (message.params.entry.text.includes('Content Security Policy')) {
      cspViolations.push(message.params.entry.text)
    }
  } else if (message.method === 'Runtime.exceptionThrown') {
    const details = message.params.exceptionDetails
    exceptions.push(details.exception?.description ?? details.text)
  }
})

function send(method, params = {}) {
  return new Promise((resolve, reject) => {
    const id = ++sequence
    pending.set(id, (message) =>
      message.error ? reject(new Error(`${method}: ${message.error.message}`)) : resolve(message.result),
    )
    ws.send(JSON.stringify({ id, method, params }))
  })
}

async function evaluate(expression) {
  const { result, exceptionDetails } = await send('Runtime.evaluate', {
    expression,
    awaitPromise: true,
    returnByValue: true,
  })
  if (exceptionDetails) fail(`Error al evaluar en la página: ${exceptionDetails.text}`)
  return result.value
}

/** Polls `expression` in the page until it is truthy. */
async function waitFor(expression, description, timeoutMs = 20_000) {
  const deadline = Date.now() + timeoutMs
  while (Date.now() < deadline) {
    try {
      const value = await evaluate(expression)
      if (value) return value
    } catch {
      // The page is navigating.
    }
    await sleep(200)
  }
  fail(`Tiempo agotado esperando: ${description}`)
}

const setValue = (selector, value) =>
  evaluate(`(() => {
    const field = document.querySelector(${JSON.stringify(selector)})
    field.value = ${JSON.stringify(value)}
    field.dispatchEvent(new Event('input', { bubbles: true }))
    return true
  })()`)

const clickButton = (text) =>
  evaluate(`(() => {
    const button = [...document.querySelectorAll('button')].find((b) => b.textContent.trim() === ${JSON.stringify(text)})
    if (!button) return false
    button.click()
    return true
  })()`)

const timerIsReady = `document.querySelector('h1')?.textContent.trim() === 'Cronómetro'
  && document.querySelector('.clock__value') != null`

// ---- Phases -------------------------------------------------------------------------------------------------
async function online() {
  if (!ADMIN_EMAIL || !ADMIN_PASSWORD) fail('Define ADMIN_EMAIL y ADMIN_PASSWORD (entorno o .env)')

  await send('Page.navigate', { url: `${BASE_URL}/login` })
  await waitFor(`document.querySelector('input[name="email"]') != null`, 'el formulario de login')
  await setValue('input[name="email"]', ADMIN_EMAIL)
  await setValue('input[name="password"]', ADMIN_PASSWORD)
  await evaluate(`document.querySelector('form').requestSubmit() ?? true`)
  await waitFor(`location.pathname === '/'`, 'la entrada en la aplicación')
  ok(`Login en la SPA (${ADMIN_EMAIL})`)

  const manifest = await evaluate(`fetch(document.querySelector('link[rel="manifest"]').href)
    .then(async (r) => ({ type: r.headers.get('content-type'), name: (await r.json()).name }))`)
  if (!manifest.type?.startsWith('application/manifest+json') || manifest.name !== 'crossfit') {
    fail(`Manifiesto incorrecto: ${JSON.stringify(manifest)}`)
  }
  ok('Manifiesto servido como application/manifest+json')

  await send('Page.navigate', { url: `${BASE_URL}/timer` })
  await waitFor(timerIsReady, 'el cronómetro')
  await waitFor(
    `navigator.serviceWorker.ready.then((registration) => registration.active?.state === 'activated')`,
    'que el service worker se active',
  )
  // A page loaded while the worker was still installing is only controlled once clients.claim() reaches it; a page
  // loaded after the activation always is, so reload once instead of depending on that timing.
  if (!(await evaluate(`navigator.serviceWorker.controller != null`))) {
    await send('Page.reload')
    await waitFor(timerIsReady, 'el cronómetro tras recargar')
  }
  await waitFor(`navigator.serviceWorker.controller != null`, 'que el service worker controle la página')
  const cached = await waitFor(
    `(async () => {
      const key = (await caches.keys()).find((name) => name.startsWith('wodtracker-'))
      if (!key) return null
      const paths = (await (await caches.open(key)).keys()).map((request) => new URL(request.url).pathname)
      return paths.length > 0 ? { key, paths } : null
    })()`,
    'la caché del service worker',
  )
  for (const expected of ['/index.html', '/manifest.webmanifest', '/icons/icon-512.png']) {
    if (!cached.paths.includes(expected)) fail(`Falta ${expected} en la caché ${cached.key}`)
  }
  if (!cached.paths.some((path) => /^\/assets\/TimerView-.+\.js$/.test(path))) {
    fail('Falta la vista del cronómetro en la caché')
  }
  ok(`Service worker activo; caché ${cached.key} con ${cached.paths.length} ficheros (cronómetro incluido)`)
}

async function offline() {
  const reachable = await fetch(`${BASE_URL}/healthz`).then(
    () => true,
    () => false,
  )
  if (reachable) fail(`${BASE_URL} sigue respondiendo: para el frontend antes de esta fase`)
  ok(`${BASE_URL} no responde`)

  await send('Page.navigate', { url: `${BASE_URL}/timer` })
  await waitFor(timerIsReady, 'el cronómetro sin conexión')
  ok('El cronómetro se abre desde la caché')

  if (!(await clickButton('Iniciar'))) fail('No está el botón Iniciar')
  await waitFor(
    `document.querySelector('.clock__status')?.textContent.trim() === 'Preparados…'`,
    'la cuenta atrás',
  )
  const first = await evaluate(`Number(document.querySelector('.clock__value').textContent)`)
  await sleep(2200)
  const second = await evaluate(`Number(document.querySelector('.clock__value').textContent)`)
  if (!(second < first)) fail(`La cuenta atrás no avanza (${first} → ${second})`)
  ok(`El cronómetro funciona sin conexión (cuenta atrás ${first} → ${second})`)
}

let exitCode = 0
try {
  await Promise.all([send('Page.enable'), send('Runtime.enable'), send('Log.enable')])
  console.log(`PWA: fase «${phase}» contra ${BASE_URL}`)
  await (phase === 'online' ? online() : offline())
  if (cspViolations.length > 0) fail(`Violaciones de la CSP:\n${cspViolations.join('\n')}`)
  if (exceptions.length > 0) fail(`Excepciones en la página:\n${exceptions.join('\n')}`)
  ok('Sin violaciones de la CSP ni excepciones')
} catch (error) {
  console.error(`  ✘ ${error instanceof CheckError ? error.message : error.stack}`)
  exitCode = 1
} finally {
  // Closing Chrome cleanly writes the service worker and its cache to the profile for the next phase.
  await send('Browser.close').catch(() => {})
  ws.close()
  await new Promise((resolve) => {
    if (chrome.exitCode != null) return resolve()
    chrome.once('exit', resolve)
    setTimeout(() => {
      chrome.kill()
      resolve()
    }, 5000)
  })
}
process.exit(exitCode)
