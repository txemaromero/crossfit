// @vitest-environment node
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { afterEach, describe, expect, it } from 'vitest'
import { precacheList, renderServiceWorker, serviceWorkerPlugin } from './serviceWorkerPlugin.js'

const TEMPLATE =
  "const VERSION = '__WODTRACKER_VERSION__'\nconst PRECACHE = ['__WODTRACKER_PRECACHE__']\n"

let tempDir

afterEach(() => {
  if (tempDir) rmSync(tempDir, { recursive: true, force: true })
  tempDir = undefined
})

/** A temporary public/ folder and template file. */
function fixture() {
  tempDir = mkdtempSync(join(tmpdir(), 'wodtracker-sw-'))
  const publicDir = join(tempDir, 'public')
  mkdirSync(join(publicDir, 'icons'), { recursive: true })
  writeFileSync(join(publicDir, 'favicon.svg'), '<svg/>')
  writeFileSync(join(publicDir, 'icons', 'icon-192.png'), 'png')
  const template = join(tempDir, 'service-worker.js')
  writeFileSync(template, TEMPLATE)
  return { publicDir, template }
}

/** Runs the plugin over a fake bundle and returns the emitted sw.js. */
function build(options, bundle) {
  const emitted = []
  serviceWorkerPlugin(options).generateBundle.call(
    { emitFile: (file) => emitted.push(file) },
    {},
    bundle,
  )
  expect(emitted).toHaveLength(1)
  expect(emitted[0].fileName).toBe('sw.js')
  return emitted[0].source
}

const BUNDLE = {
  'index.html': { type: 'asset', source: '<html>' },
  'assets/index-abc.js': { type: 'chunk', code: 'app()' },
  'assets/TimerView-def.js': { type: 'chunk', code: 'timer()' },
  'assets/index-abc.js.map': { type: 'asset', source: '{}' },
}

describe('precacheList', () => {
  it('lists the shell, the bundle and public/, without source maps or the worker itself', () => {
    expect(
      precacheList(
        ['index.html', 'assets/b.js', 'assets/a.js', 'assets/a.js.map', 'sw.js'],
        ['favicon.svg', 'icons/icon-192.png'],
      ),
    ).toEqual([
      '/index.html',
      '/assets/a.js',
      '/assets/b.js',
      '/favicon.svg',
      '/icons/icon-192.png',
    ])
  })
})

describe('renderServiceWorker', () => {
  it('fills in the version and the list', () => {
    expect(renderServiceWorker(TEMPLATE, ['/index.html'], 'abc123')).toBe(
      'const VERSION = \'abc123\'\nconst PRECACHE = ["/index.html"]\n',
    )
  })

  it('refuses a template without the placeholders', () => {
    expect(() => renderServiceWorker('const x = 1', [], 'v')).toThrow('marcadores')
  })
})

describe('serviceWorkerPlugin', () => {
  it('only runs when building', () => {
    expect(serviceWorkerPlugin({ template: '', publicDir: '' }).apply).toBe('build')
  })

  it('emits sw.js with every file of the build and of public/', () => {
    const options = fixture()

    const source = build(options, BUNDLE)

    expect(source).toContain(
      'const PRECACHE = ["/index.html","/assets/TimerView-def.js","/assets/index-abc.js","/favicon.svg","/icons/icon-192.png"]',
    )
    expect(source).toMatch(/const VERSION = '[0-9a-f]{12}'/)
  })

  it('changes the version when any file changes, and only then', () => {
    const options = fixture()
    const version = (source) => source.match(/const VERSION = '(\w+)'/)[1]

    const first = version(build(options, BUNDLE))
    expect(version(build(options, BUNDLE))).toBe(first)

    const changedChunk = {
      ...BUNDLE,
      'assets/TimerView-def.js': { type: 'chunk', code: 'timer(2)' },
    }
    expect(version(build(options, changedChunk))).not.toBe(first)

    writeFileSync(join(options.publicDir, 'favicon.svg'), '<svg id="nuevo"/>')
    expect(version(build(options, BUNDLE))).not.toBe(first)
  })
})
