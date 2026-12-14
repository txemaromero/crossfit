<script setup>
import { computed, ref } from 'vue'
import FormField from '@/components/FormField.vue'
import { COUNTDOWN_SECONDS, TIMER_MODES, useTimer } from '@/composables/useTimer'
import { useWakeLock } from '@/composables/useWakeLock'
import { beep } from '@/utils/beep'
import { labelOf, WOD_TYPE_LABELS } from '@/utils/labels'

const sounds = {
  tick: { frequency: 660, durationMs: 120 },
  go: { frequency: 990, durationMs: 400 },
  round: { frequency: 880, durationMs: 300 },
  finish: { frequency: 520, durationMs: 800 },
}

const soundOn = ref(true)
const timer = useTimer({
  onBeep: (kind) => {
    if (soundOn.value) beep(sounds[kind])
  },
})

const minutesInput = ref(String(timer.minutes.value))
const locked = computed(() => ['countdown', 'running', 'paused'].includes(timer.status.value))

// The screen stays on from the countdown until the workout ends or the timer is reset, pauses included.
const wakeLock = useWakeLock(locked)
const screenMessage = computed(() => {
  if (!wakeLock.supported) {
    return 'Este navegador no puede mantener la pantalla encendida: desactiva el bloqueo automático durante el WOD.'
  }
  if (wakeLock.locked.value) {
    return 'Pantalla encendida hasta que termines o reinicies el cronómetro.'
  }
  if (locked.value) {
    return 'No se ha podido mantener la pantalla encendida (¿ahorro de batería?).'
  }
  return 'La pantalla se mantendrá encendida mientras el cronómetro esté en marcha.'
})

const modeHelp = {
  FOR_TIME: 'Cronómetro ascendente: pulsa «Terminar» al acabar el WOD.',
  AMRAP: 'Cuenta atrás: haz tantas rondas como puedas antes de que llegue a cero.',
  EMOM: 'Un intervalo por minuto: aviso sonoro y visual al empezar cada minuto.',
}

const statusLabel = computed(
  () =>
    ({
      idle: 'Listo',
      countdown: 'Preparados…',
      running: '¡Vamos!',
      paused: 'En pausa',
      finished: 'Terminado',
    })[timer.status.value],
)

function selectMode(mode) {
  timer.configure({ mode, minutes: minutesInput.value })
}

function applyMinutes() {
  timer.configure({ minutes: minutesInput.value })
  minutesInput.value = String(timer.minutes.value)
}
</script>

<template>
  <section>
    <header class="page-header">
      <div>
        <h1>Cronómetro</h1>
        <p>For Time, AMRAP o EMOM con cuenta atrás de {{ COUNTDOWN_SECONDS }} segundos</p>
      </div>
    </header>

    <div class="card stack timer-card" :class="{ 'timer-card--flash': timer.flash.value }">
      <div class="mode-tabs" role="tablist" aria-label="Modo del cronómetro">
        <button
          v-for="mode in TIMER_MODES"
          :key="mode"
          type="button"
          role="tab"
          class="btn"
          :class="timer.mode.value === mode ? 'btn-primary' : 'btn-secondary'"
          :aria-selected="timer.mode.value === mode"
          :disabled="locked"
          @click="selectMode(mode)"
        >
          {{ labelOf(WOD_TYPE_LABELS, mode) }}
        </button>
      </div>
      <p class="small muted">{{ modeHelp[timer.mode.value] }}</p>

      <div v-if="timer.mode.value !== 'FOR_TIME'" class="row">
        <FormField
          v-slot="{ attrs }"
          :label="timer.mode.value === 'AMRAP' ? 'Duración (minutos)' : 'Minutos (rondas)'"
        >
          <input
            v-model="minutesInput"
            v-bind="attrs"
            class="input minutes-input"
            type="number"
            min="1"
            max="99"
            inputmode="numeric"
            :disabled="locked"
            @change="applyMinutes"
          />
        </FormField>
      </div>

      <div class="clock" aria-live="polite">
        <p class="clock__status">{{ statusLabel }}</p>
        <p v-if="timer.status.value === 'countdown'" class="clock__value clock__value--countdown">
          {{ timer.countdownRemaining.value }}
        </p>
        <p v-else class="clock__value mono" role="timer">{{ timer.display.value }}</p>
        <p v-if="timer.mode.value === 'EMOM' && timer.round.value > 0" class="clock__round">
          Ronda {{ timer.round.value }} de {{ timer.minutes.value }}
        </p>
      </div>

      <div class="timer-actions">
        <button
          v-if="timer.status.value === 'idle' || timer.status.value === 'finished'"
          type="button"
          class="btn btn-primary"
          @click="timer.start"
        >
          Iniciar
        </button>
        <button
          v-else-if="timer.status.value === 'paused'"
          type="button"
          class="btn btn-primary"
          @click="timer.start"
        >
          Reanudar
        </button>
        <button v-else type="button" class="btn btn-primary" @click="timer.pause">Pausar</button>
        <button
          v-if="timer.mode.value === 'FOR_TIME' && locked"
          type="button"
          class="btn btn-secondary"
          @click="timer.stop"
        >
          Terminar
        </button>
        <button
          type="button"
          class="btn btn-secondary"
          :disabled="timer.status.value === 'idle'"
          @click="timer.reset"
        >
          Reiniciar
        </button>
      </div>

      <label class="checkbox">
        <input v-model="soundOn" type="checkbox" />
        Aviso sonoro
      </label>
      <p class="small muted screen-status">{{ screenMessage }}</p>
    </div>
  </section>
</template>

<style scoped>
.timer-card {
  max-width: 640px;
  margin: 0 auto;
  transition: background-color 200ms ease;
}

.timer-card--flash {
  background: var(--color-warning-bg);
  border-color: var(--color-warning-border);
}

.mode-tabs {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: var(--space-2);
}

.minutes-input {
  max-width: 140px;
}

.clock {
  text-align: center;
  padding: var(--space-6) 0;
}

.clock__status {
  font-size: var(--text-sm);
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.08em;
  color: var(--color-text-muted);
}

.clock__value {
  font-size: clamp(3.5rem, 18vw, 7rem);
  font-weight: 700;
  line-height: 1.1;
  font-variant-numeric: tabular-nums;
}

.clock__value--countdown {
  color: var(--color-warning);
}

.clock__round {
  font-size: var(--text-xl);
  font-weight: 600;
}

.timer-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: var(--space-3);
}

.timer-actions .btn {
  min-width: 120px;
  min-height: 48px;
}

@media (prefers-reduced-motion: reduce) {
  .timer-card {
    transition: none;
  }
}
</style>
