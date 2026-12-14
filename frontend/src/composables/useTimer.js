import { computed, getCurrentScope, onScopeDispose, ref } from 'vue'

export const TIMER_MODES = ['FOR_TIME', 'AMRAP', 'EMOM']
export const COUNTDOWN_SECONDS = 10
const TICK_MS = 100
const MINUTE_MS = 60_000

/**
 * Workout timer: a 10 s countdown and then
 *  - FOR_TIME: stopwatch counting up until it is stopped,
 *  - AMRAP: countdown of `minutes`,
 *  - EMOM: `minutes` one-minute intervals with a round counter and an alert at the start of every minute.
 * Time is measured with timestamps, so pausing and slow ticks never lose precision.
 *
 * @param {{now?: () => number, onBeep?: (kind: 'tick'|'go'|'round'|'finish') => void}} options
 */
export function useTimer({ now = () => Date.now(), onBeep = () => {} } = {}) {
  const mode = ref('FOR_TIME')
  const minutes = ref(12)
  const running = ref(false)
  const started = ref(false)
  const finished = ref(false)
  /** True for a moment at the start of every EMOM minute (visual alert). */
  const flash = ref(false)
  const elapsedMs = ref(0)

  let accumulatedMs = 0
  let segmentStart = 0
  let interval = null
  let lastSecondBeeped = null
  let lastRound = 0
  let flashTimeout = null

  const countdownMs = COUNTDOWN_SECONDS * 1000
  const durationMs = computed(() => (mode.value === 'FOR_TIME' ? null : minutes.value * MINUTE_MS))

  const inCountdown = computed(() => started.value && elapsedMs.value < countdownMs)
  const workoutMs = computed(() => {
    const value = Math.max(0, elapsedMs.value - countdownMs)
    return durationMs.value == null ? value : Math.min(value, durationMs.value)
  })

  /** 'idle' | 'countdown' | 'running' | 'paused' | 'finished' */
  const status = computed(() => {
    if (finished.value) return 'finished'
    if (!started.value) return 'idle'
    if (!running.value) return 'paused'
    return inCountdown.value ? 'countdown' : 'running'
  })

  const countdownRemaining = computed(() =>
    Math.max(0, Math.ceil((countdownMs - elapsedMs.value) / 1000)),
  )

  /** Current round (EMOM), 1-based. */
  const round = computed(() => {
    if (mode.value !== 'EMOM' || inCountdown.value || !started.value) return 0
    return Math.min(Math.floor(workoutMs.value / MINUTE_MS) + 1, minutes.value)
  })

  /** Milliseconds shown on the clock: elapsed (FOR_TIME), remaining (AMRAP) or remaining in the minute (EMOM). */
  const displayMs = computed(() => {
    if (status.value === 'idle') {
      return durationMs.value == null ? 0 : mode.value === 'EMOM' ? MINUTE_MS : durationMs.value
    }
    if (mode.value === 'FOR_TIME') return workoutMs.value
    if (mode.value === 'AMRAP') return durationMs.value - workoutMs.value
    if (finished.value) return 0
    return MINUTE_MS - (workoutMs.value % MINUTE_MS)
  })

  const display = computed(() => formatClock(displayMs.value, mode.value === 'FOR_TIME'))

  function currentElapsed() {
    return accumulatedMs + (running.value ? now() - segmentStart : 0)
  }

  function tick() {
    elapsedMs.value = currentElapsed()
    if (elapsedMs.value < countdownMs) {
      const remaining = Math.ceil((countdownMs - elapsedMs.value) / 1000)
      if (remaining <= 3 && remaining !== lastSecondBeeped) {
        lastSecondBeeped = remaining
        onBeep('tick')
      }
      return
    }
    if (lastSecondBeeped !== 0) {
      lastSecondBeeped = 0
      lastRound = 1
      onBeep('go')
    }
    if (durationMs.value != null && elapsedMs.value - countdownMs >= durationMs.value) {
      finish()
      return
    }
    if (mode.value === 'EMOM' && round.value > lastRound) {
      lastRound = round.value
      onBeep('round')
      showFlash()
    }
  }

  function showFlash() {
    flash.value = true
    clearTimeout(flashTimeout)
    flashTimeout = setTimeout(() => {
      flash.value = false
    }, 1000)
  }

  function startInterval() {
    clearInterval(interval)
    interval = setInterval(tick, TICK_MS)
  }

  function start() {
    if (status.value === 'finished') reset()
    if (running.value) return
    if (!started.value) {
      accumulatedMs = 0
      lastSecondBeeped = null
      lastRound = 0
      started.value = true
    }
    segmentStart = now()
    running.value = true
    startInterval()
    tick()
  }

  function pause() {
    if (!running.value) return
    accumulatedMs = currentElapsed()
    running.value = false
    clearInterval(interval)
    elapsedMs.value = accumulatedMs
  }

  /** Stops a FOR_TIME workout keeping the final time. */
  function stop() {
    if (!started.value) return
    pause()
    finished.value = true
    onBeep('finish')
  }

  function finish() {
    accumulatedMs = countdownMs + durationMs.value
    elapsedMs.value = accumulatedMs
    running.value = false
    finished.value = true
    clearInterval(interval)
    onBeep('finish')
  }

  function reset() {
    clearInterval(interval)
    clearTimeout(flashTimeout)
    accumulatedMs = 0
    elapsedMs.value = 0
    running.value = false
    started.value = false
    finished.value = false
    flash.value = false
    lastSecondBeeped = null
    lastRound = 0
  }

  /** Changes mode or duration; only allowed while the timer is not in use. */
  function configure({ mode: newMode = mode.value, minutes: newMinutes = minutes.value } = {}) {
    if (started.value && !finished.value) return
    reset()
    mode.value = TIMER_MODES.includes(newMode) ? newMode : 'FOR_TIME'
    minutes.value = Math.min(Math.max(Math.round(Number(newMinutes) || 1), 1), 99)
  }

  if (getCurrentScope()) {
    onScopeDispose(reset)
  }

  return {
    mode,
    minutes,
    status,
    display,
    displayMs,
    countdownRemaining,
    round,
    flash,
    workoutMs,
    start,
    pause,
    stop,
    reset,
    configure,
  }
}

/** 65_000 -> "01:05"; rounds up remaining time so the clock never shows 00:00 before the end. */
export function formatClock(ms, roundDown = true) {
  const totalSeconds = roundDown ? Math.floor(ms / 1000) : Math.ceil(ms / 1000)
  const mins = Math.floor(totalSeconds / 60)
  const secs = totalSeconds % 60
  return `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`
}
