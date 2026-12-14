<script setup>
import { onMounted } from 'vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import LoadingState from '@/components/LoadingState.vue'
import TypeBadge from '@/components/TypeBadge.vue'
import { useBenchmarksStore } from '@/stores/benchmarks'
import { formatShortDate } from '@/utils/dates'

const benchmarks = useBenchmarksStore()

onMounted(benchmarks.fetchAll)
</script>

<template>
  <section>
    <header class="page-header">
      <div>
        <h1>Benchmarks</h1>
        <p>WODs de referencia para medir tu evolución</p>
      </div>
    </header>

    <LoadingState v-if="benchmarks.loading && benchmarks.items.length === 0" />
    <ErrorState
      v-else-if="benchmarks.error"
      :error="benchmarks.error"
      @retry="benchmarks.fetchAll"
    />
    <EmptyState
      v-else-if="benchmarks.items.length === 0"
      title="Todavía no hay benchmarks"
      description="El administrador aún no ha creado ninguno."
    />
    <ul v-else class="grid grid-3 benchmark-list">
      <li v-for="benchmark in benchmarks.items" :key="benchmark.id">
        <RouterLink
          :to="{ name: 'benchmark-detail', params: { id: benchmark.id } }"
          class="card benchmark-card"
        >
          <div class="row-between">
            <h2 class="benchmark-card__name">{{ benchmark.name }}</h2>
            <TypeBadge :type="benchmark.type" />
          </div>
          <div v-if="benchmark.myBest">
            <p class="small muted">Mejor marca</p>
            <p class="benchmark-card__best mono">{{ benchmark.myBest.result }}</p>
            <p class="small muted">{{ formatShortDate(benchmark.myBest.createdAt) }}</p>
          </div>
          <p v-else class="small muted">Sin marcas todavía</p>
        </RouterLink>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.benchmark-list {
  list-style: none;
  margin: 0;
  padding: 0;
}

.benchmark-card {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  height: 100%;
  text-decoration: none;
  transition: border-color var(--transition);
}

.benchmark-card:hover {
  border-color: var(--color-border-strong);
}

.benchmark-card__name {
  font-size: var(--text-lg);
}

.benchmark-card__best {
  font-size: var(--text-xl);
  font-weight: 700;
}
</style>
