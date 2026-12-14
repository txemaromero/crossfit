/**
 * Percentage calculator: training loads as a percentage of the 1RM (one-repetition maximum) of a lift.
 */

/** Percentages of the 1RM listed by the calculator. */
export const PERCENTAGES = Object.freeze([50, 55, 60, 65, 70, 75, 80, 85, 90, 95, 100])

/** Increments the loads can be rounded to, in kg: the smallest jump the plates of the box allow. */
export const ROUNDING_OPTIONS = Object.freeze([
  { value: 0, label: 'Sin redondear' },
  { value: 1, label: '1 kg' },
  { value: 2.5, label: '2,5 kg' },
])

/** 2,5 kg: a pair of the 1,25 kg plates that every box has. */
export const DEFAULT_ROUNDING = 2.5

/** Range accepted for a custom percentage. */
export const MIN_PERCENT = 1
export const MAX_PERCENT = 150

/**
 * Load for `percent` % of `oneRepMax`, rounded to the nearest multiple of `step` kg (0 keeps the exact value),
 * always with at most 2 decimals.
 */
export function loadFor(oneRepMax, percent, step = 0) {
  const exact = (oneRepMax * percent) / 100
  const rounded = step > 0 ? Math.round(exact / step) * step : exact
  return Math.round(rounded * 100) / 100
}

/** One row per percentage: `{percent, load}`. */
export function loadTable(oneRepMax, step = 0, percentages = PERCENTAGES) {
  return percentages.map((percent) => ({ percent, load: loadFor(oneRepMax, percent, step) }))
}
