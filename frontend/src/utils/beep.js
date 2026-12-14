let audioContext = null

function context() {
  const AudioContextClass = globalThis.AudioContext ?? globalThis.webkitAudioContext
  if (!AudioContextClass) return null
  audioContext ??= new AudioContextClass()
  return audioContext
}

/**
 * Short tone with the Web Audio API, used by the timer. Does nothing when audio is not available (or not yet
 * allowed by the browser).
 */
export function beep({ frequency = 880, durationMs = 180, volume = 0.2 } = {}) {
  const ctx = context()
  if (!ctx) return
  if (ctx.state === 'suspended') {
    ctx.resume().catch(() => {})
  }
  const oscillator = ctx.createOscillator()
  const gain = ctx.createGain()
  oscillator.type = 'sine'
  oscillator.frequency.value = frequency
  gain.gain.value = volume
  oscillator.connect(gain)
  gain.connect(ctx.destination)
  const end = ctx.currentTime + durationMs / 1000
  gain.gain.setTargetAtTime(0, end - 0.03, 0.01)
  oscillator.start()
  oscillator.stop(end)
}
