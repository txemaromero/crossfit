import {
  BarElement,
  CategoryScale,
  Chart,
  Legend,
  LinearScale,
  LineElement,
  PointElement,
  Tooltip,
} from 'chart.js'
import { formatDayMonth, formatDateTime } from './dates'
import { formatScore, formatWeight } from './resultFormat'

let registered = false

/** Registers only the Chart.js pieces the app uses (keeps the bundle small). */
export function registerCharts() {
  if (registered) return
  Chart.register(CategoryScale, LinearScale, PointElement, LineElement, BarElement, Tooltip, Legend)
  registered = true
}

/** Categorical slots 1-3 of the validated chart palette (light surface). */
export const SERIES_COLORS = ['#257de0', '#f47230', '#00b894']
const SURFACE = '#ffffff'
const TEXT_SECONDARY = '#6b7280'
const GRID = '#e5e7eb'

const AXIS = {
  grid: { color: GRID, lineWidth: 1, drawTicks: false },
  border: { display: false },
  ticks: { color: TEXT_SECONDARY, padding: 8 },
}

/** Formatter of a value of each kind of progress chart. */
export function progressValueFormatter(kind) {
  if (kind === 'weight') return (value) => `${formatWeight(value)} kg`
  return (value) => formatScore(kind, Math.round(value))
}

const AXIS_TITLES = {
  FOR_TIME: 'Tiempo (mm:ss) · menos es mejor',
  AMRAP: 'Rondas + repeticiones',
  EMOM: 'Rondas completadas',
  weight: 'Peso (kg)',
}

/**
 * Chart.js configuration of an evolution chart (one series).
 *
 * @param {{createdAt: string, value: number}[]} points chronological
 * @param {'FOR_TIME'|'AMRAP'|'EMOM'|'weight'} kind
 */
export function buildProgressChart(points, kind) {
  const format = progressValueFormatter(kind)
  return {
    data: {
      labels: points.map((point) => formatDayMonth(point.createdAt)),
      datasets: [
        {
          data: points.map((point) => point.value),
          borderColor: SERIES_COLORS[0],
          backgroundColor: SERIES_COLORS[0],
          borderWidth: 2,
          borderCapStyle: 'round',
          borderJoinStyle: 'round',
          pointRadius: 4,
          pointHoverRadius: 6,
          pointBorderColor: SURFACE,
          pointBorderWidth: 2,
          pointHitRadius: 12,
          tension: 0,
        },
      ],
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      animation: false,
      interaction: { mode: 'index', intersect: false },
      plugins: {
        legend: { display: false },
        tooltip: {
          displayColors: false,
          callbacks: {
            title: (items) => formatDateTime(points[items[0].dataIndex].createdAt),
            label: (item) => format(item.parsed.y),
          },
        },
      },
      scales: {
        x: { ...AXIS, grid: { display: false } },
        y: {
          ...AXIS,
          title: { display: true, text: AXIS_TITLES[kind], color: TEXT_SECONDARY },
          ticks: { ...AXIS.ticks, callback: (value) => format(value) },
          beginAtZero: kind === 'EMOM',
        },
      },
    },
  }
}

export const ACTIVITY_SERIES = [
  { key: 'wods', label: 'WODs' },
  { key: 'benchmarks', label: 'Benchmarks' },
  { key: 'personalRecords', label: 'Récords' },
]

/**
 * Chart.js configuration of the weekly activity (stacked columns, one colour per kind of activity).
 *
 * @param {{weekStart: string, wods: number, benchmarks: number, personalRecords: number}[]} weeks
 */
export function buildActivityChart(weeks) {
  return {
    data: {
      labels: weeks.map((week) => `Sem. ${formatDayMonth(week.weekStart)}`),
      datasets: ACTIVITY_SERIES.map((series, index) => ({
        label: series.label,
        data: weeks.map((week) => week[series.key]),
        backgroundColor: SERIES_COLORS[index],
        borderColor: SURFACE,
        borderWidth: { top: 2 },
        borderSkipped: 'bottom',
        borderRadius: 4,
        maxBarThickness: 24,
        stack: 'activity',
      })),
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      animation: false,
      interaction: { mode: 'index', intersect: false },
      plugins: {
        legend: {
          position: 'top',
          align: 'start',
          labels: {
            color: TEXT_SECONDARY,
            usePointStyle: true,
            pointStyle: 'rectRounded',
            boxHeight: 8,
          },
        },
        tooltip: {
          callbacks: {
            label: (item) => `${item.dataset.label}: ${item.parsed.y}`,
          },
        },
      },
      scales: {
        x: { ...AXIS, stacked: true, grid: { display: false } },
        y: {
          ...AXIS,
          stacked: true,
          beginAtZero: true,
          title: { display: true, text: 'Registros', color: TEXT_SECONDARY },
          ticks: { ...AXIS.ticks, precision: 0 },
        },
      },
    },
  }
}
