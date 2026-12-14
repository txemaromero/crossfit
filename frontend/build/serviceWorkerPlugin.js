import { createHash } from 'node:crypto'
import { readFileSync, readdirSync, statSync } from 'node:fs'
import { join, relative, sep } from 'node:path'

const VERSION_PLACEHOLDER = '__WODTRACKER_VERSION__'
const PRECACHE_PLACEHOLDER = "['__WODTRACKER_PRECACHE__']"
export const SERVICE_WORKER_FILE = 'sw.js'

/**
 * URLs the service worker caches on install: the SPA shell, every file of the bundle (all the lazy views, the timer
 * included) and every file of public/. Source maps and the service worker itself are left out.
 *
 * @param {string[]} bundleFiles file names of the Vite bundle, relative to dist/
 * @param {string[]} publicFiles file names of public/, relative to it, with "/" as separator
 */
export function precacheList(bundleFiles, publicFiles) {
  const files = [...bundleFiles, ...publicFiles].filter(
    (file) => !file.endsWith('.map') && file !== 'index.html' && file !== SERVICE_WORKER_FILE,
  )
  return ['/index.html', ...[...new Set(files)].sort().map((file) => `/${file}`)]
}

/** The service worker with its version and precache list filled in. */
export function renderServiceWorker(template, precache, version) {
  if (!template.includes(VERSION_PLACEHOLDER) || !template.includes(PRECACHE_PLACEHOLDER)) {
    throw new Error(
      'La plantilla del service worker no tiene los marcadores de versión y de precarga',
    )
  }
  return template
    .replace(VERSION_PLACEHOLDER, version)
    .replace(PRECACHE_PLACEHOLDER, JSON.stringify(precache))
}

/** Files under `dir`, relative to it and with "/" as separator. */
function filesIn(dir) {
  return readdirSync(dir, { recursive: true })
    .map(String)
    .filter((file) => statSync(join(dir, file)).isFile())
    .map((file) => relative(dir, join(dir, file)).split(sep).join('/'))
}

/**
 * Vite plugin that emits /sw.js from `template` when building. The version is a hash of every file it caches (and
 * of the template), so any change in the build creates a new cache and the old one is deleted.
 *
 * @param {{template: string, publicDir: string}} options absolute paths
 */
export function serviceWorkerPlugin({ template, publicDir }) {
  return {
    name: 'wodtracker:service-worker',
    apply: 'build',
    enforce: 'post',
    generateBundle(_options, bundle) {
      const publicFiles = filesIn(publicDir)
      const source = readFileSync(template, 'utf8')
      const hash = createHash('sha256').update(source)
      for (const [file, output] of Object.entries(bundle).sort(([a], [b]) => a.localeCompare(b))) {
        hash.update(file).update(output.type === 'chunk' ? output.code : output.source)
      }
      for (const file of publicFiles) {
        hash.update(file).update(readFileSync(join(publicDir, file)))
      }
      this.emitFile({
        type: 'asset',
        fileName: SERVICE_WORKER_FILE,
        source: renderServiceWorker(
          source,
          precacheList(Object.keys(bundle), publicFiles),
          hash.digest('hex').slice(0, 12),
        ),
      })
    },
  }
}
