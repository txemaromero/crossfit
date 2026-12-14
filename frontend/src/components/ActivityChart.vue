<script setup>
import { computed } from 'vue'
import { Bar } from 'vue-chartjs'
import { ACTIVITY_SERIES, buildActivityChart, registerCharts } from '@/utils/charts'
import { formatShortDate } from '@/utils/dates'

registerCharts()

const props = defineProps({
  /** StatsResponse.weeklyActivity */
  weeks: { type: Array, required: true },
})

const chart = computed(() => buildActivityChart(props.weeks))
</script>

<template>
  <figure class="activity-chart">
    <div
      class="activity-chart__canvas"
      role="img"
      aria-label="Actividad semanal de los últimos 30 días: WODs, benchmarks y récords registrados"
    >
      <Bar :data="chart.data" :options="chart.options" />
    </div>
    <figcaption>
      <div class="table-wrapper">
        <table class="table">
          <caption class="sr-only">
            Registros por semana
          </caption>
          <thead>
            <tr>
              <th scope="col">Semana del</th>
              <th v-for="series in ACTIVITY_SERIES" :key="series.key" scope="col">
                {{ series.label }}
              </th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="week in weeks" :key="week.weekStart">
              <td>{{ formatShortDate(week.weekStart) }}</td>
              <td v-for="series in ACTIVITY_SERIES" :key="series.key">{{ week[series.key] }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </figcaption>
  </figure>
</template>

<style scoped>
.activity-chart {
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.activity-chart__canvas {
  position: relative;
  height: 280px;
}
</style>
