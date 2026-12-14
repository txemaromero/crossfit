/**
 * Date helpers in Spanish (es-ES). The API sends dates as "2026-03-21" and local date-times as
 * "2026-03-21T10:15:00" (time zone of the box); both are formatted as wall-clock values, never shifted by the
 * browser time zone.
 */

const LOCALE = 'es-ES'
const UTC = 'UTC'

const longDate = new Intl.DateTimeFormat(LOCALE, {
  day: 'numeric',
  month: 'long',
  year: 'numeric',
  timeZone: UTC,
})
const weekdayDate = new Intl.DateTimeFormat(LOCALE, {
  weekday: 'long',
  day: 'numeric',
  month: 'long',
  year: 'numeric',
  timeZone: UTC,
})
const shortDate = new Intl.DateTimeFormat(LOCALE, {
  day: 'numeric',
  month: 'short',
  year: 'numeric',
  timeZone: UTC,
})
const dayMonth = new Intl.DateTimeFormat(LOCALE, { day: 'numeric', month: 'short', timeZone: UTC })
const time = new Intl.DateTimeFormat(LOCALE, { hour: '2-digit', minute: '2-digit', timeZone: UTC })

const ISO_DATE_TIME = /^(\d{4})-(\d{2})-(\d{2})(?:T(\d{2}):(\d{2})(?::(\d{2}))?)?/

/** Date (in UTC) holding the wall-clock value of an ISO date or local date-time, or null. */
export function toWallClockDate(value) {
  const match = value ? ISO_DATE_TIME.exec(value) : null
  if (!match) return null
  const [, year, month, day, hours = '0', minutes = '0', seconds = '0'] = match
  return new Date(Date.UTC(+year, +month - 1, +day, +hours, +minutes, +seconds))
}

function format(formatter, value) {
  const date = toWallClockDate(value)
  return date ? formatter.format(date) : ''
}

/** "2026-03-21" -> "21 de marzo de 2026". */
export function formatLongDate(value) {
  return format(longDate, value)
}

/** "2026-03-21" -> "Sábado, 21 de marzo de 2026". */
export function formatWeekdayDate(value) {
  const text = format(weekdayDate, value)
  return text ? text.charAt(0).toUpperCase() + text.slice(1) : ''
}

/** "2026-03-21" -> "21 mar 2026". */
export function formatShortDate(value) {
  return format(shortDate, value)
}

/** "2026-03-21" -> "21 mar". */
export function formatDayMonth(value) {
  return format(dayMonth, value)
}

/** "2026-03-21T10:15:00" -> "21 mar 2026, 10:15". */
export function formatDateTime(value) {
  const date = toWallClockDate(value)
  return date ? `${shortDate.format(date)}, ${time.format(date)}` : ''
}

/** Local date of the browser as "YYYY-MM-DD". */
export function todayIso(now = new Date()) {
  const year = now.getFullYear()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}
