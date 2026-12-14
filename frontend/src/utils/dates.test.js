import { describe, expect, it } from 'vitest'
import {
  formatDateTime,
  formatDayMonth,
  formatLongDate,
  formatShortDate,
  formatWeekdayDate,
  todayIso,
  toWallClockDate,
} from './dates'

describe('dates', () => {
  it('formats ISO dates in Spanish without shifting the day', () => {
    expect(formatLongDate('2026-03-21')).toBe('21 de marzo de 2026')
    expect(formatWeekdayDate('2026-03-21')).toBe('Sábado, 21 de marzo de 2026')
    expect(formatShortDate('2026-01-01')).toMatch(/^1 ene\.? 2026$/)
    expect(formatDayMonth('2026-12-31')).toMatch(/^31 dic\.?$/)
  })

  it('formats local date-times as wall-clock values', () => {
    expect(formatDateTime('2026-03-21T19:30:00')).toMatch(/^21 mar\.? 2026, 19:30$/)
    expect(formatShortDate('2026-03-21T23:59:00')).toMatch(/^21 mar/)
  })

  it('returns an empty string for missing or invalid values', () => {
    expect(formatLongDate(null)).toBe('')
    expect(formatDateTime('ayer')).toBe('')
    expect(formatWeekdayDate('')).toBe('')
    expect(toWallClockDate(undefined)).toBeNull()
  })

  it('gives the local date of the browser', () => {
    expect(todayIso(new Date(2026, 2, 5, 23, 59))).toBe('2026-03-05')
  })
})
