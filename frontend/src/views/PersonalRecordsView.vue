<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import * as prsApi from '@/api/prs'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import FormField from '@/components/FormField.vue'
import LoadingState from '@/components/LoadingState.vue'
import PercentageCalculator from '@/components/PercentageCalculator.vue'
import ProgressChart from '@/components/ProgressChart.vue'
import { useAsync } from '@/composables/useAsync'
import { usePrsStore } from '@/stores/prs'
import { useUiStore } from '@/stores/ui'
import { formatDateTime, formatShortDate } from '@/utils/dates'
import { EXERCISE_LABELS, labelOf } from '@/utils/labels'
import { liftFeedback } from '@/utils/personalBest'
import { formatWeight } from '@/utils/resultFormat'
import { toOptionalNumber, validatePersonalRecord } from '@/utils/validation'

const prs = usePrsStore()
const ui = useUiStore()

const form = reactive({ exercise: '', weight: '' })
const errors = ref({})
const saving = ref(false)

const selectedExercise = ref('')
const {
  data: records,
  loading: recordsLoading,
  error: recordsError,
  run: loadRecords,
} = useAsync(() => prsApi.listMyRecords(selectedExercise.value), { initialData: [] })

const chartPoints = computed(() =>
  records.value.map((record) => ({ createdAt: record.createdAt, value: Number(record.weight) })),
)
const newestFirst = computed(() => [...records.value].reverse())
const bestRecordId = computed(
  () => prs.best.find((record) => record.exercise === selectedExercise.value)?.id,
)

watch(selectedExercise, (exercise) => {
  if (exercise) loadRecords()
})

onMounted(async () => {
  await prs.fetchBest()
  if (!prs.error) {
    selectedExercise.value = prs.best[0]?.exercise ?? prs.exercises[0] ?? ''
    form.exercise = selectedExercise.value
  }
})

async function addRecord() {
  errors.value = validatePersonalRecord(form)
  if (Object.keys(errors.value).length > 0) return
  saving.value = true
  const exercise = form.exercise
  const weight = toOptionalNumber(form.weight)
  // Best lift before this one: the store reloads the best marks when the new one is saved.
  const previousBest = prs.best.find((record) => record.exercise === exercise)?.weight
  try {
    await prs.addRecord({ exercise, weight })
    const feedback = liftFeedback(labelOf(EXERCISE_LABELS, exercise), weight, previousBest)
    if (feedback.record) {
      ui.record(feedback.message)
    } else {
      ui.success(feedback.message)
    }
    form.weight = ''
    if (selectedExercise.value === form.exercise) {
      await loadRecords()
    } else {
      selectedExercise.value = form.exercise
    }
  } catch (e) {
    errors.value = e.fieldErrors ?? {}
    if (!e.fieldErrors?.weight) ui.error(e.message)
  } finally {
    saving.value = false
  }
}

const toDelete = ref(null)
const deleting = ref(false)

async function confirmDelete() {
  deleting.value = true
  try {
    await prs.removeRecord(toDelete.value.id)
    ui.success('Marca eliminada')
    toDelete.value = null
    await loadRecords()
  } catch (e) {
    ui.error(e.message)
  } finally {
    deleting.value = false
  }
}
</script>

<template>
  <section>
    <header class="page-header">
      <div>
        <h1>Récords personales</h1>
        <p>Tus mejores marcas en levantamientos</p>
      </div>
    </header>

    <LoadingState v-if="prs.loading && prs.exercises.length === 0" />
    <ErrorState v-else-if="prs.error" :error="prs.error" @retry="prs.fetchBest" />
    <template v-else>
      <div class="grid grid-2">
        <article class="card">
          <h2 class="card-title">Registrar marca</h2>
          <form class="stack" novalidate @submit.prevent="addRecord">
            <FormField v-slot="{ attrs }" label="Ejercicio" :error="errors.exercise">
              <select v-model="form.exercise" v-bind="attrs" class="input" name="exercise">
                <option v-for="exercise in prs.exercises" :key="exercise" :value="exercise">
                  {{ labelOf(EXERCISE_LABELS, exercise) }}
                </option>
              </select>
            </FormField>
            <FormField v-slot="{ attrs }" label="Peso (kg)" :error="errors.weight">
              <input
                v-model="form.weight"
                v-bind="attrs"
                class="input"
                inputmode="decimal"
                placeholder="Ej: 100"
                name="weight"
              />
            </FormField>
            <div class="form-actions">
              <button type="submit" class="btn btn-primary" :disabled="saving">
                {{ saving ? 'Guardando…' : 'Registrar marca' }}
              </button>
            </div>
          </form>
        </article>

        <article class="card">
          <h2 class="card-title">Mejores marcas</h2>
          <p v-if="prs.best.length === 0" class="muted small">
            Aún no has registrado ninguna marca.
          </p>
          <ul v-else class="best-list">
            <li v-for="record in prs.best" :key="record.exercise" class="row-between">
              <button
                type="button"
                class="best-list__exercise"
                :aria-pressed="selectedExercise === record.exercise"
                @click="selectedExercise = record.exercise"
              >
                {{ labelOf(EXERCISE_LABELS, record.exercise) }}
              </button>
              <span>
                <strong>{{ formatWeight(record.weight) }} kg</strong>
                <span class="small muted"> · {{ formatShortDate(record.createdAt) }}</span>
              </span>
            </li>
          </ul>
        </article>
      </div>

      <PercentageCalculator
        v-model:exercise="selectedExercise"
        class="section"
        :exercises="prs.exercises"
        :best="prs.best"
      />

      <article class="card evolution section">
        <div class="row-between">
          <h2 class="card-title">Evolución</h2>
          <FormField v-slot="{ attrs }" label="Ejercicio">
            <select
              v-model="selectedExercise"
              v-bind="attrs"
              class="input"
              name="evolution-exercise"
            >
              <option v-for="exercise in prs.exercises" :key="exercise" :value="exercise">
                {{ labelOf(EXERCISE_LABELS, exercise) }}
              </option>
            </select>
          </FormField>
        </div>

        <LoadingState v-if="recordsLoading && records.length === 0" />
        <ErrorState v-else-if="recordsError" :error="recordsError" @retry="loadRecords" />
        <EmptyState
          v-else-if="records.length === 0"
          title="Sin marcas en este ejercicio"
          description="Registra tu primera marca para empezar a ver tu evolución."
        />
        <template v-else>
          <p v-if="records.length < 2" class="muted small">
            Registra al menos dos marcas para ver la gráfica de evolución.
          </p>
          <ProgressChart
            v-else
            :points="chartPoints"
            kind="weight"
            :label="`Evolución del peso en ${labelOf(EXERCISE_LABELS, selectedExercise)}`"
          />
          <div class="table-wrapper records-table">
            <table class="table">
              <thead>
                <tr>
                  <th scope="col">Fecha</th>
                  <th scope="col">Peso</th>
                  <th scope="col"><span class="sr-only">Acciones</span></th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="record in newestFirst" :key="record.id">
                  <td>{{ formatDateTime(record.createdAt) }}</td>
                  <td>
                    {{ formatWeight(record.weight) }} kg
                    <span v-if="record.id === bestRecordId" class="badge">Mejor marca</span>
                  </td>
                  <td class="actions">
                    <button type="button" class="btn btn-ghost btn-sm" @click="toDelete = record">
                      Eliminar
                    </button>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </template>
      </article>
    </template>

    <ConfirmDialog
      :open="toDelete != null"
      title="Eliminar marca"
      :message="`Se eliminará la marca de ${toDelete ? formatWeight(toDelete.weight) : ''} kg.`"
      :busy="deleting"
      @confirm="confirmDelete"
      @cancel="toDelete = null"
    />
  </section>
</template>

<style scoped>
.best-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.best-list li {
  padding-bottom: var(--space-2);
  border-bottom: 1px solid var(--color-border);
}

.best-list li:last-child {
  border-bottom: none;
}

.best-list__exercise {
  background: none;
  border: none;
  padding: 0;
  cursor: pointer;
  text-align: left;
  text-decoration: underline;
  text-decoration-color: var(--color-border-strong);
  text-underline-offset: 3px;
}

.best-list__exercise[aria-pressed='true'] {
  font-weight: 700;
  text-decoration-color: currentColor;
}

.section {
  margin-top: var(--space-4);
}

.evolution {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.records-table {
  margin-top: var(--space-2);
}
</style>
