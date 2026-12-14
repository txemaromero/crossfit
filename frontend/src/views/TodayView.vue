<script setup>
import { onMounted } from 'vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import LoadingState from '@/components/LoadingState.vue'
import WodCard from '@/components/WodCard.vue'
import { useWodsStore } from '@/stores/wods'
import { formatWeekdayDate, todayIso } from '@/utils/dates'

const wods = useWodsStore()
const today = todayIso()

onMounted(wods.fetchToday)
</script>

<template>
  <section>
    <header class="page-header">
      <div>
        <h1>WOD del día</h1>
        <p>{{ formatWeekdayDate(today) }}</p>
      </div>
    </header>

    <LoadingState v-if="wods.loading && wods.today.length === 0" />
    <ErrorState v-else-if="wods.error" :error="wods.error" @retry="wods.fetchToday" />
    <EmptyState
      v-else-if="wods.today.length === 0"
      title="Hoy no hay ningún WOD programado"
      description="Consulta el catálogo de WODs o aprovecha para trabajar un benchmark."
    >
      <RouterLink :to="{ name: 'wods' }" class="btn btn-secondary">Ver WODs</RouterLink>
      <RouterLink :to="{ name: 'benchmarks' }" class="btn btn-secondary">Ver benchmarks</RouterLink>
    </EmptyState>
    <div v-else class="stack">
      <WodCard v-for="wod in wods.today" :key="wod.id" :wod="wod" :today="today" />
    </div>
  </section>
</template>
