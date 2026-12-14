<script setup>
import { computed, reactive, ref, watch } from 'vue'
import FormField from './FormField.vue'
import { buildResult, resultToFields, validateResultFields } from '@/utils/resultFormat'

const props = defineProps({
  /** FOR_TIME | AMRAP | EMOM */
  type: { type: String, required: true },
  /** Existing result to edit, in canonical format. */
  initialResult: { type: String, default: '' },
  submitLabel: { type: String, default: 'Guardar resultado' },
  submitting: { type: Boolean, default: false },
  /** Field errors returned by the API (`errors.result`). */
  serverErrors: { type: Object, default: () => ({}) },
  showCancel: { type: Boolean, default: true },
})

const emit = defineEmits(['submit', 'cancel'])

const fields = reactive(resultToFields(props.type, props.initialResult))
const errors = ref({})
const touched = ref(false)

watch(
  () => [props.type, props.initialResult],
  () => {
    Object.assign(fields, resultToFields(props.type, props.initialResult))
    errors.value = {}
    touched.value = false
  },
)

const preview = computed(() => {
  const current = validateResultFields(props.type, fields)
  return Object.keys(current).length === 0 ? buildResult(props.type, fields) : ''
})

watch(fields, () => {
  if (touched.value) {
    errors.value = validateResultFields(props.type, fields)
  }
})

const resultError = computed(() => errors.value.result || props.serverErrors.result || '')

function submit() {
  touched.value = true
  errors.value = validateResultFields(props.type, fields)
  if (Object.keys(errors.value).length === 0) {
    emit('submit', buildResult(props.type, fields))
  }
}
</script>

<template>
  <form class="stack" novalidate @submit.prevent="submit">
    <div v-if="type === 'FOR_TIME'" class="form-grid form-grid-2">
      <FormField v-slot="{ attrs }" label="Minutos" :error="errors.minutes">
        <input
          v-model="fields.minutes"
          v-bind="attrs"
          class="input"
          type="number"
          inputmode="numeric"
          min="0"
          max="9999"
          placeholder="mm"
          name="minutes"
        />
      </FormField>
      <FormField v-slot="{ attrs }" label="Segundos" :error="errors.seconds">
        <input
          v-model="fields.seconds"
          v-bind="attrs"
          class="input"
          type="number"
          inputmode="numeric"
          min="0"
          max="59"
          placeholder="ss"
          name="seconds"
        />
      </FormField>
    </div>

    <div v-else-if="type === 'AMRAP'" class="form-grid form-grid-2">
      <FormField v-slot="{ attrs }" label="Rondas completas" :error="errors.rounds">
        <input
          v-model="fields.rounds"
          v-bind="attrs"
          class="input"
          type="number"
          inputmode="numeric"
          min="0"
          placeholder="Ej: 12"
          name="rounds"
        />
      </FormField>
      <FormField
        v-slot="{ attrs }"
        label="Repeticiones adicionales"
        :error="errors.reps"
        hint="Repeticiones de la ronda incompleta"
      >
        <input
          v-model="fields.reps"
          v-bind="attrs"
          class="input"
          type="number"
          inputmode="numeric"
          min="0"
          max="999"
          placeholder="Ej: 5"
          name="reps"
        />
      </FormField>
    </div>

    <FormField v-else v-slot="{ attrs }" label="Rondas completadas" :error="errors.rounds">
      <input
        v-model="fields.rounds"
        v-bind="attrs"
        class="input"
        type="number"
        inputmode="numeric"
        min="1"
        placeholder="Ej: 10"
        name="rounds"
      />
    </FormField>

    <FormField
      v-slot="{ attrs }"
      label="Peso utilizado (kg)"
      :error="errors.weight"
      hint="Opcional. Hasta 2 decimales"
    >
      <input
        v-model="fields.weight"
        v-bind="attrs"
        class="input"
        type="text"
        inputmode="decimal"
        placeholder="Ej: 43"
        name="weight"
      />
    </FormField>

    <p v-if="resultError" class="alert alert-error" role="alert">{{ resultError }}</p>
    <p v-else-if="preview" class="small muted">
      Se guardará como <strong class="mono">{{ preview }}</strong>
    </p>

    <div class="form-actions">
      <button
        v-if="showCancel"
        type="button"
        class="btn btn-secondary"
        :disabled="submitting"
        @click="emit('cancel')"
      >
        Cancelar
      </button>
      <button type="submit" class="btn btn-primary" :disabled="submitting">
        {{ submitting ? 'Guardando…' : submitLabel }}
      </button>
    </div>
  </form>
</template>
