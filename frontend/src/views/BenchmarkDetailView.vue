<script setup>
import { computed, ref } from 'vue'
import * as benchmarksApi from '@/api/benchmarks'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import ErrorState from '@/components/ErrorState.vue'
import LoadingState from '@/components/LoadingState.vue'
import ProgressChart from '@/components/ProgressChart.vue'
import ResultForm from '@/components/ResultForm.vue'
import TypeBadge from '@/components/TypeBadge.vue'
import { useAsync } from '@/composables/useAsync'
import { useUiStore } from '@/stores/ui'
import { formatDateTime } from '@/utils/dates'
import { benchmarkFeedback } from '@/utils/personalBest'

const props = defineProps({
  id: { type: Number, required: true },
})

const ui = useUiStore()

const { data, loading, error, run } = useAsync(
  async () => {
    const [benchmark, history] = await Promise.all([
      benchmarksApi.getBenchmark(props.id),
      benchmarksApi.listMyBenchmarkResults(props.id),
    ])
    return { benchmark, history }
  },
  { immediate: true },
)

const benchmark = computed(() => data.value?.benchmark)
const history = computed(() => data.value?.history ?? [])
const newestFirst = computed(() => [...history.value].reverse())
const chartPoints = computed(() =>
  history.value.map((result) => ({ createdAt: result.createdAt, value: result.score })),
)

const formKey = ref(0)
const submitting = ref(false)
const serverErrors = ref({})
const toDelete = ref(null)
const deleting = ref(false)

async function register(result) {
  submitting.value = true
  serverErrors.value = {}
  // As loaded before registering: run() below brings the new best mark.
  const before = benchmark.value
  try {
    const created = await benchmarksApi.registerBenchmarkResult(props.id, result)
    const feedback = benchmarkFeedback(before, created)
    if (feedback.record) {
      ui.record(feedback.message)
    } else {
      ui.success(feedback.message)
    }
    formKey.value += 1
    await run()
  } catch (e) {
    serverErrors.value = e.fieldErrors ?? {}
    if (!e.fieldErrors?.result) ui.error(e.message)
  } finally {
    submitting.value = false
  }
}

async function confirmDelete() {
  deleting.value = true
  try {
    await benchmarksApi.deleteBenchmarkResult(toDelete.value.id)
    ui.success('Resultado eliminado')
    toDelete.value = null
    await run()
  } catch (e) {
    ui.error(e.message)
  } finally {
    deleting.value = false
  }
}
</script>

<template>
  <section>
    <LoadingState v-if="loading && !data" />
    <ErrorState
      v-else-if="error"
      :error="error"
      title="No se ha podido cargar el benchmark"
      @retry="run"
    />
    <template v-else-if="benchmark">
      <header class="page-header">
        <div>
          <RouterLink :to="{ name: 'benchmarks' }" class="small muted">← Benchmarks</RouterLink>
          <div class="row">
            <h1>{{ benchmark.name }}</h1>
            <TypeBadge :type="benchmark.type" />
          </div>
          <p v-if="benchmark.myBest">
            Mejor marca: <strong class="mono">{{ benchmark.myBest.result }}</strong>
          </p>
        </div>
      </header>

      <div class="grid grid-2">
        <article class="card">
          <h2 class="card-title">Descripción</h2>
          <p class="pre-line small">{{ benchmark.description }}</p>
        </article>
        <article class="card">
          <h2 class="card-title">Registrar resultado</h2>
          <p class="card-subtitle">Puedes repetir el benchmark tantas veces como quieras</p>
          <ResultForm
            :key="formKey"
            :type="benchmark.type"
            submit-label="Registrar resultado"
            :show-cancel="false"
            :submitting="submitting"
            :server-errors="serverErrors"
            @submit="register"
          />
        </article>
      </div>

      <article class="card evolution">
        <h2 class="card-title">Evolución</h2>
        <p v-if="history.length < 2" class="muted small">
          Registra al menos dos resultados para ver tu evolución.
        </p>
        <ProgressChart
          v-else
          :points="chartPoints"
          :kind="benchmark.type"
          :label="`Evolución de tus resultados en ${benchmark.name}`"
        />
      </article>

      <article class="card evolution">
        <h2 class="card-title">Mis resultados</h2>
        <p v-if="history.length === 0" class="muted small">
          Aún no has registrado ningún resultado.
        </p>
        <div v-else class="table-wrapper">
          <table class="table">
            <thead>
              <tr>
                <th scope="col">Fecha</th>
                <th scope="col">Resultado</th>
                <th scope="col"><span class="sr-only">Acciones</span></th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="result in newestFirst" :key="result.id">
                <td>{{ formatDateTime(result.createdAt) }}</td>
                <td class="mono">
                  {{ result.result }}
                  <span v-if="benchmark.myBest?.resultId === result.id" class="badge"
                    >Mejor marca</span
                  >
                </td>
                <td class="actions">
                  <button type="button" class="btn btn-ghost btn-sm" @click="toDelete = result">
                    Eliminar
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </article>

      <ConfirmDialog
        :open="toDelete != null"
        title="Eliminar resultado"
        :message="`Se eliminará el resultado ${toDelete?.result ?? ''}.`"
        :busy="deleting"
        @confirm="confirmDelete"
        @cancel="toDelete = null"
      />
    </template>
  </section>
</template>

<style scoped>
.evolution {
  margin-top: var(--space-4);
}
</style>
