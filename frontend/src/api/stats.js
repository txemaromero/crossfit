import { data, http } from './client'

/** Totals, weekly activity of the last 30 days and last result of the authenticated user. */
export function getMyStats() {
  return data(http.get('/stats/me'))
}
