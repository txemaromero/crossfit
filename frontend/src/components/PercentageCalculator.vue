<script setup>
import { computed, ref, watch } from 'vue'
import FormField from '@/components/FormField.vue'
import { EXERCISE_LABELS, labelOf } from '@/utils/labels'
import {
  DEFAULT_ROUNDING,
  MAX_PERCENT,
  MIN_PERCENT,
  ROUNDING_OPTIONS,
  loadFor,
  loadTable,
} from '@/utils/percentages'
import { MAX_WEIGHT, formatWeight } from '@/utils/resultFormat'
import { toOptionalNumber } from '@/utils/validation'

/**
 * Training loads as a percentage of the 1RM. The 1RM starts as the athlete's best lift in the exercise (and
 * follows it when a new record is logged), but it can be edited to plan with another value.
 */
const props = defineProps({
  exercises: { type: Array, required: true },
  /** Best lift per exercise: `{exercise, weight}`. */
  best: { type: Array, required: true },
})

/** Selected exercise, shared with the page. */
const exercise = defineModel('exercise', { type: String, default: '' })

const oneRepMaxInput = ref('')
const step = ref(DEFAULT_ROUNDING)
const customInput = ref('')

const bestWeight = computed(
  () => props.best.find((record) => record.exercise === exercise.value)?.weight ?? null,
)

watch(
  [exercise, bestWeight],
  ([, weight]) => {
    oneRepMaxInput.value = weight == null ? '' : formatWeight(weight)
  },
  { immediate: true },
)

const oneRepMax = computed(() => toOptionalNumber(oneRepMaxInput.value))
const oneRepMaxError = computed(() => {
  if (oneRepMax.value == null) return ''
  return Number.isFinite(oneRepMax.value) && oneRepMax.value > 0 && oneRepMax.value <= MAX_WEIGHT
    ? ''
    : 'Introduce un peso mayor que 0 y de como máximo 999,99 kg'
})
const validOneRepMax = computed(() =>
  oneRepMax.value != null && !oneRepMaxError.value ? oneRepMax.value : null,
)

const rows = computed(() =>
  validOneRepMax.value == null ? [] : loadTable(validOneRepMax.value, step.value),
)

const customPercent = computed(() => toOptionalNumber(customInput.value))
const customError = computed(() => {
  if (customPercent.value == null) return ''
  return Number.isFinite(customPercent.value) &&
    customPercent.value >= MIN_PERCENT &&
    customPercent.value <= MAX_PERCENT
    ? ''
    : `Introduce un porcentaje entre ${MIN_PERCENT} y ${MAX_PERCENT}`
})
const customLoad = computed(() =>
  validOneRepMax.value == null || customPercent.value == null || customError.value
    ? null
    : loadFor(validOneRepMax.value, customPercent.value, step.value),
)

const oneRepMaxHint = computed(() =>
  bestWeight.value == null
    ? 'Aún no tienes marca en este ejercicio: escribe tu 1RM'
    : 'Tu mejor marca; puedes cambiarla para planificar',
)
</script>

<template>
  <article class="card calculator">
    <h2 class="card-title">Calculadora de porcentajes</h2>
    <p class="card-subtitle">Cargas de entrenamiento a partir de tu 1RM</p>

    <div class="calculator__body">
      <div class="stack">
        <FormField v-slot="{ attrs }" label="Ejercicio">
          <select v-model="exercise" v-bind="attrs" class="input" name="calculator-exercise">
            <option v-for="option in exercises" :key="option" :value="option">
              {{ labelOf(EXERCISE_LABELS, option) }}
            </option>
          </select>
        </FormField>
        <FormField
          v-slot="{ attrs }"
          label="1RM (kg)"
          :error="oneRepMaxError"
          :hint="oneRepMaxHint"
        >
          <input
            v-model="oneRepMaxInput"
            v-bind="attrs"
            class="input"
            inputmode="decimal"
            placeholder="Ej: 100"
            name="one-rep-max"
          />
        </FormField>
        <FormField v-slot="{ attrs }" label="Redondear a">
          <select v-model.number="step" v-bind="attrs" class="input" name="rounding">
            <option v-for="option in ROUNDING_OPTIONS" :key="option.value" :value="option.value">
              {{ option.label }}
            </option>
          </select>
        </FormField>
        <FormField v-slot="{ attrs }" label="Otro porcentaje (%)" :error="customError">
          <input
            v-model="customInput"
            v-bind="attrs"
            class="input"
            inputmode="decimal"
            placeholder="Ej: 72,5"
            name="custom-percent"
          />
        </FormField>

        <p v-if="customLoad != null" class="custom-load" role="status">
          El {{ formatWeight(customPercent) }} % de {{ formatWeight(validOneRepMax) }} kg son
          <strong>{{ formatWeight(customLoad) }} kg</strong>
        </p>
      </div>

      <div>
        <p v-if="rows.length === 0" class="muted small">Introduce tu 1RM para ver las cargas.</p>
        <div v-else class="table-wrapper">
          <table class="table">
            <caption class="sr-only">
              Cargas para un 1RM de
              {{
                formatWeight(validOneRepMax)
              }}
              kg
            </caption>
            <thead>
              <tr>
                <th scope="col">Porcentaje</th>
                <th scope="col">Peso</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in rows" :key="row.percent">
                <td>{{ row.percent }} %</td>
                <td>
                  <strong>{{ formatWeight(row.load) }} kg</strong>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </div>
  </article>
</template>

<style scoped>
.calculator__body {
  display: grid;
  gap: var(--space-4);
  margin-top: var(--space-4);
}

@media (min-width: 900px) {
  .calculator__body {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    align-items: start;
  }
}

.custom-load {
  margin: 0;
  padding: var(--space-3) var(--space-4);
  border-radius: var(--radius);
  background: var(--color-info-bg);
  border: 1px solid var(--color-info-border);
  color: var(--color-info);
}
</style>
