<script setup>
import { computed } from 'vue'
import { Line } from 'vue-chartjs'
import { buildProgressChart, registerCharts } from '@/utils/charts'

registerCharts()

const props = defineProps({
  /** Chronological points: {createdAt, value}. */
  points: { type: Array, required: true },
  /** FOR_TIME | AMRAP | EMOM | weight */
  kind: { type: String, required: true },
  /** Accessible description of the chart. */
  label: { type: String, required: true },
})

const chart = computed(() => buildProgressChart(props.points, props.kind))
</script>

<template>
  <figure class="progress-chart">
    <div class="progress-chart__canvas" role="img" :aria-label="label">
      <Line :data="chart.data" :options="chart.options" />
    </div>
    <figcaption class="sr-only">{{ label }}</figcaption>
  </figure>
</template>

<style scoped>
.progress-chart {
  margin: 0;
}

.progress-chart__canvas {
  position: relative;
  height: 260px;
}
</style>
