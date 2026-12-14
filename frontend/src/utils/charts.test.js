import { describe, expect, it } from 'vitest'
import {
  buildActivityChart,
  buildProgressChart,
  progressValueFormatter,
  SERIES_COLORS,
} from './charts'
import { EXERCISE_LABELS, labelOf, optionsOf, WOD_TYPE_LABELS } from './labels'

const points = [
  { createdAt: '2026-03-01T19:30:00', value: 405 },
  { createdAt: '2026-03-15T19:30:00', value: 330 },
]

describe('buildProgressChart', () => {
  it('plots For Time results as seconds but shows mm:ss', () => {
    const { data, options } = buildProgressChart(points, 'FOR_TIME')

    expect(data.datasets).toHaveLength(1)
    expect(data.datasets[0].data).toEqual([405, 330])
    expect(data.datasets[0].borderWidth).toBe(2)
    expect(data.labels[0]).toMatch(/^1 mar/)
    expect(options.plugins.legend.display).toBe(false)
    expect(options.scales.y.title.text).toContain('mm:ss')
    expect(options.scales.y.ticks.callback(330)).toBe('05:30')
    expect(options.plugins.tooltip.callbacks.label({ parsed: { y: 405 } })).toBe('06:45')
    expect(options.plugins.tooltip.callbacks.title([{ dataIndex: 1 }])).toMatch(/15 mar.* 19:30/)
  })

  it('formats every kind of value', () => {
    expect(progressValueFormatter('AMRAP')(18007)).toBe('18+7')
    expect(progressValueFormatter('EMOM')(10)).toBe('10')
    expect(progressValueFormatter('weight')(122.5)).toBe('122.5 kg')
    expect(buildProgressChart(points, 'EMOM').options.scales.y.beginAtZero).toBe(true)
  })
})

describe('buildActivityChart', () => {
  it('stacks one coloured series per kind of activity', () => {
    const weeks = [
      { weekStart: '2026-03-09', wods: 2, benchmarks: 1, personalRecords: 0 },
      { weekStart: '2026-03-16', wods: 1, benchmarks: 0, personalRecords: 3 },
    ]

    const { data, options } = buildActivityChart(weeks)

    expect(data.datasets.map((dataset) => dataset.label)).toEqual(['WODs', 'Benchmarks', 'Récords'])
    expect(data.datasets.map((dataset) => dataset.backgroundColor)).toEqual(SERIES_COLORS)
    expect(data.datasets[2].data).toEqual([0, 3])
    expect(data.datasets[0].maxBarThickness).toBeLessThanOrEqual(24)
    expect(options.scales.y.stacked).toBe(true)
    expect(
      options.plugins.tooltip.callbacks.label({ dataset: { label: 'WODs' }, parsed: { y: 2 } }),
    ).toBe('WODs: 2')
  })
})

describe('labels', () => {
  it('translates enumerations and builds select options', () => {
    expect(labelOf(EXERCISE_LABELS, 'BACK_SQUAT')).toBe('Sentadilla trasera')
    expect(labelOf(WOD_TYPE_LABELS, 'DESCONOCIDO')).toBe('DESCONOCIDO')
    expect(labelOf(WOD_TYPE_LABELS, null)).toBe('')
    expect(optionsOf(WOD_TYPE_LABELS)[0]).toEqual({ value: 'FOR_TIME', label: 'For Time' })
  })
})
