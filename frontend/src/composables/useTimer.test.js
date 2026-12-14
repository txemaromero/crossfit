import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { effectScope } from 'vue'
import { COUNTDOWN_SECONDS, formatClock, useTimer } from './useTimer'

const COUNTDOWN_MS = COUNTDOWN_SECONDS * 1000

describe('useTimer', () => {
  let scope
  let beeps
  let timer

  function create(options = {}) {
    scope = effectScope()
    beeps = []
    timer = scope.run(() => useTimer({ onBeep: (kind) => beeps.push(kind), ...options }))
    return timer
  }

  beforeEach(() => {
    vi.useFakeTimers()
  })

  afterEach(() => {
    scope?.stop()
    vi.useRealTimers()
  })

  it('starts with a 10 second countdown and beeps the last three seconds', () => {
    create()
    expect(timer.status.value).toBe('idle')
    expect(timer.display.value).toBe('00:00')

    timer.start()
    expect(timer.status.value).toBe('countdown')
    expect(timer.countdownRemaining.value).toBe(10)

    vi.advanceTimersByTime(7500)
    expect(timer.countdownRemaining.value).toBe(3)
    vi.advanceTimersByTime(2500)

    expect(timer.status.value).toBe('running')
    expect(beeps).toEqual(['tick', 'tick', 'tick', 'go'])
  })

  it('counts up in For Time, pauses, resumes and stops', () => {
    create()
    timer.start()
    vi.advanceTimersByTime(COUNTDOWN_MS + 65_000)
    expect(timer.display.value).toBe('01:05')

    timer.pause()
    expect(timer.status.value).toBe('paused')
    vi.advanceTimersByTime(30_000)
    expect(timer.display.value).toBe('01:05')

    timer.start()
    vi.advanceTimersByTime(5_000)
    expect(timer.display.value).toBe('01:10')

    timer.stop()
    expect(timer.status.value).toBe('finished')
    expect(timer.display.value).toBe('01:10')
    expect(beeps.at(-1)).toBe('finish')
  })

  it('counts down an AMRAP and finishes by itself', () => {
    create()
    timer.configure({ mode: 'AMRAP', minutes: 2 })
    expect(timer.display.value).toBe('02:00')

    timer.start()
    vi.advanceTimersByTime(COUNTDOWN_MS + 30_500)
    expect(timer.display.value).toBe('01:30')

    vi.advanceTimersByTime(90_000)
    expect(timer.status.value).toBe('finished')
    expect(timer.display.value).toBe('00:00')
    expect(beeps.filter((kind) => kind === 'finish')).toHaveLength(1)
  })

  it('runs EMOM rounds with a sound and visual alert every minute', () => {
    create()
    timer.configure({ mode: 'EMOM', minutes: 3 })
    expect(timer.display.value).toBe('01:00')

    timer.start()
    vi.advanceTimersByTime(COUNTDOWN_MS + 100)
    expect(timer.round.value).toBe(1)

    vi.advanceTimersByTime(60_000)
    expect(timer.round.value).toBe(2)
    expect(timer.flash.value).toBe(true)
    expect(beeps.filter((kind) => kind === 'round')).toHaveLength(1)
    vi.advanceTimersByTime(1_000)
    expect(timer.flash.value).toBe(false)
    expect(timer.display.value).toBe('00:59')

    vi.advanceTimersByTime(120_000)
    expect(timer.status.value).toBe('finished')
    expect(timer.round.value).toBe(3)
    expect(beeps.filter((kind) => kind === 'round')).toHaveLength(2)
  })

  it('cannot be reconfigured while in use and resets cleanly', () => {
    create()
    timer.start()
    timer.configure({ mode: 'EMOM' })
    expect(timer.mode.value).toBe('FOR_TIME')

    timer.reset()
    expect(timer.status.value).toBe('idle')
    timer.configure({ mode: 'EMOM', minutes: 500 })
    expect(timer.mode.value).toBe('EMOM')
    expect(timer.minutes.value).toBe(99)
    timer.configure({ mode: 'CHIPPER', minutes: 'abc' })
    expect(timer.mode.value).toBe('FOR_TIME')
    expect(timer.minutes.value).toBe(1)
  })

  it('starts again after finishing and ignores repeated actions', () => {
    create()
    timer.configure({ mode: 'AMRAP', minutes: 1 })
    timer.start()
    timer.start()
    vi.advanceTimersByTime(COUNTDOWN_MS + 60_000)
    expect(timer.status.value).toBe('finished')
    timer.pause()
    timer.stop()

    timer.start()
    expect(timer.status.value).toBe('countdown')
  })

  it('formats clock values', () => {
    expect(formatClock(65_400)).toBe('01:05')
    expect(formatClock(65_400, false)).toBe('01:06')
    expect(formatClock(0)).toBe('00:00')
  })
})
