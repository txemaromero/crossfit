import { describe, expect, it } from 'vitest'
import { DEFAULT_ROUNDING, PERCENTAGES, ROUNDING_OPTIONS, loadFor, loadTable } from './percentages'

describe('loadFor', () => {
  it('keeps the exact load without rounding', () => {
    expect(loadFor(100, 75)).toBe(75)
    expect(loadFor(102, 75)).toBe(76.5)
    expect(loadFor(87.5, 85)).toBe(74.38)
  })

  it('rounds to the nearest multiple of the step', () => {
    expect(loadFor(102, 75, 2.5)).toBe(77.5)
    expect(loadFor(102, 70, 2.5)).toBe(72.5)
    expect(loadFor(102, 75, 1)).toBe(77)
    expect(loadFor(87.5, 85, 1)).toBe(74)
  })

  it('accepts percentages above 100 and decimals', () => {
    expect(loadFor(100, 105, 2.5)).toBe(105)
    expect(loadFor(100, 72.5)).toBe(72.5)
  })
})

describe('loadTable', () => {
  it('lists every percentage from 50 to 100 % in steps of 5', () => {
    const table = loadTable(120, 2.5)
    expect(table.map((row) => row.percent)).toEqual(PERCENTAGES)
    expect(table[0]).toEqual({ percent: 50, load: 60 })
    expect(table.at(-1)).toEqual({ percent: 100, load: 120 })
    expect(table.find((row) => row.percent === 65)).toEqual({ percent: 65, load: 77.5 })
  })

  it('rounds to 2,5 kg by default, one of the options offered', () => {
    expect(ROUNDING_OPTIONS.map((option) => option.value)).toContain(DEFAULT_ROUNDING)
  })
})
