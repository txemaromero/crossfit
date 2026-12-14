<script setup>
import { computed } from 'vue'
import { getMyStats } from '@/api/stats'
import ActivityChart from '@/components/ActivityChart.vue'
import ErrorState from '@/components/ErrorState.vue'
import LoadingState from '@/components/LoadingState.vue'
import TypeBadge from '@/components/TypeBadge.vue'
import { useAsync } from '@/composables/useAsync'
import { formatDateTime } from '@/utils/dates'

const { data: stats, loading, error, run } = useAsync(getMyStats, { immediate: true })

const tiles = computed(() =>
  stats.value
    ? [
        { label: 'WODs completados', value: stats.value.totals.wodsCompleted },
        { label: 'Resultados en benchmarks', value: stats.value.totals.benchmarkResults },
        { label: 'Marcas registradas', value: stats.value.totals.personalRecords },
      ]
    : [],
)

const lastResultLink = computed(() => {
  const last = stats.value?.lastResult
  if (!last) return null
  return last.kind === 'WOD'
    ? { name: 'wod-result', params: { id: last.referenceId } }
    : { name: 'benchmark-detail', params: { id: last.referenceId } }
})
</script>

<template>
  <section>
    <header class="page-header">
      <div>
        <h1>Estadísticas</h1>
        <p>Tu actividad de un vistazo</p>
      </div>
    </header>

    <LoadingState v-if="loading && !stats" />
    <ErrorState v-else-if="error" :error="error" @retry="run" />
    <div v-else-if="stats" class="stack">
      <div class="grid grid-3">
        <article v-for="tile in tiles" :key="tile.label" class="card">
          <p class="stat-label">{{ tile.label }}</p>
          <p class="stat-value">{{ tile.value }}</p>
        </article>
      </div>

      <article class="card">
        <h2 class="card-title">Actividad de los últimos 30 días</h2>
        <p class="card-subtitle">Registros por semana (de lunes a domingo)</p>
        <ActivityChart :weeks="stats.weeklyActivity" />
      </article>

      <article class="card">
        <h2 class="card-title">Último resultado</h2>
        <p v-if="!stats.lastResult" class="muted small">
          Todavía no has registrado ningún resultado.
        </p>
        <div v-else class="row-between">
          <div class="stack-sm">
            <div class="row">
              <strong>{{ stats.lastResult.name }}</strong>
              <TypeBadge :type="stats.lastResult.type" />
              <span class="badge">{{ stats.lastResult.kind === 'WOD' ? 'WOD' : 'Benchmark' }}</span>
            </div>
            <p class="small muted">{{ formatDateTime(stats.lastResult.createdAt) }}</p>
          </div>
          <div class="row">
            <span class="stat-value mono">{{ stats.lastResult.result }}</span>
            <RouterLink :to="lastResultLink" class="btn btn-secondary btn-sm">Ver</RouterLink>
          </div>
        </div>
      </article>
    </div>
  </section>
</template>
