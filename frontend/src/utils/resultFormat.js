/**
 * Canonical format of WOD and benchmark results, mirror of ResultFormat in wod-service.
 *
 * | Type     | Format | Example | Score                          |
 * |----------|--------|---------|--------------------------------|
 * | FOR_TIME | mm:ss  | 05:30   | seconds (less is better)       |
 * | AMRAP    | R+r    | 12+5    | R * 1000 + r (more is better)  |
 * | EMOM     | R      | 10      | rounds (more is better)        |
 *
 * Any result may end with the load used: " @ Nkg" (05:30 @ 43kg).
 */

export const MAX_MINUTES = 9999
export const MAX_ROUNDS = 9999
export const MAX_EXTRA_REPS = 999
export const MAX_WEIGHT = 999.99

const WITH_WEIGHT = /^(.*?)\s*@\s*(\d{1,3}(?:[.,]\d{1,2})?)\s*kg$/i
const TIME = /^(\d{1,4}):([0-5]\d)$/
const ROUNDS_AND_REPS = /^(\d{1,4})\s*\+\s*(\d{1,3})$/
const ROUNDS = /^(\d{1,4})$/
const INTEGER = /^\d+$/
const WEIGHT = /^\d{1,3}(?:[.,]\d{1,2})?$/

export class ResultFormatError extends Error {
  constructor(message) {
    super(message)
    this.name = 'ResultFormatError'
  }
}

/**
 * Parses and normalizes a result text.
 *
 * @returns {{text: string, score: number, weight: number|null, minutes?: number, seconds?: number,
 *   rounds?: number, reps?: number}}
 * @throws {ResultFormatError} when the text does not follow the format of the type
 */
export function parseResult(type, input) {
  if (input == null || String(input).trim() === '') {
    throw new ResultFormatError('El resultado es obligatorio')
  }
  let value = String(input).trim()
  let weight = null
  if (value.includes('@')) {
    const match = WITH_WEIGHT.exec(value)
    if (!match) {
      throw new ResultFormatError(
        "El peso debe indicarse al final con el formato ' @ Nkg' (p. ej. 05:30 @ 43kg)",
      )
    }
    value = match[1]
    weight = Number(match[2].replace(',', '.'))
    if (weight <= 0) {
      throw new ResultFormatError('El peso utilizado debe ser mayor que 0 kg')
    }
  }
  const parsed = parseScore(type, value)
  if (parsed.score <= 0) {
    throw new ResultFormatError('El resultado debe ser mayor que cero')
  }
  const text = weight == null ? parsed.text : `${parsed.text} @ ${formatWeight(weight)}kg`
  return { ...parsed, text, weight }
}

function parseScore(type, value) {
  if (type === 'FOR_TIME') {
    const match = TIME.exec(value)
    if (!match) {
      throw new ResultFormatError(
        'El resultado de un For Time debe ser un tiempo mm:ss (p. ej. 05:30)',
      )
    }
    const minutes = Number(match[1])
    const seconds = Number(match[2])
    return { text: formatTime(minutes, seconds), score: minutes * 60 + seconds, minutes, seconds }
  }
  if (type === 'AMRAP') {
    const match = ROUNDS_AND_REPS.exec(value)
    if (!match) {
      throw new ResultFormatError(
        'El resultado de un AMRAP debe tener el formato rondas+repeticiones (p. ej. 12+5)',
      )
    }
    const rounds = Number(match[1])
    const reps = Number(match[2])
    return { text: `${rounds}+${reps}`, score: rounds * 1000 + reps, rounds, reps }
  }
  if (type === 'EMOM') {
    const match = ROUNDS.exec(value)
    if (!match) {
      throw new ResultFormatError(
        'El resultado de un EMOM debe ser el número de rondas completadas (p. ej. 10)',
      )
    }
    const rounds = Number(match[1])
    return { text: String(rounds), score: rounds, rounds }
  }
  throw new ResultFormatError(`Tipo de WOD desconocido: ${type}`)
}

/**
 * Validates the fields of the result form. Empty strings count as missing.
 *
 * @param {'FOR_TIME'|'AMRAP'|'EMOM'} type
 * @param {{minutes?, seconds?, rounds?, reps?, weight?}} fields
 * @returns {Record<string, string>} error message per field (empty when valid)
 */
export function validateResultFields(type, fields) {
  const errors = {}
  const integer = (name, label, min, max, { required = true } = {}) => {
    const raw = blankToNull(fields[name])
    if (raw == null) {
      if (required) errors[name] = `${label} es obligatorio`
      return 0
    }
    if (!INTEGER.test(raw) || Number(raw) < min || Number(raw) > max) {
      errors[name] = `${label} debe ser un número entero entre ${min} y ${max}`
      return 0
    }
    return Number(raw)
  }

  let total
  if (type === 'FOR_TIME') {
    total =
      integer('minutes', 'Minutos', 0, MAX_MINUTES) * 60 + integer('seconds', 'Segundos', 0, 59)
  } else if (type === 'AMRAP') {
    total =
      integer('rounds', 'Rondas', 0, MAX_ROUNDS) * 1000 +
      integer('reps', 'Repeticiones', 0, MAX_EXTRA_REPS, { required: false })
  } else {
    total = integer('rounds', 'Rondas', 0, MAX_ROUNDS)
  }
  if (Object.keys(errors).length === 0 && total <= 0) {
    errors.result = 'El resultado debe ser mayor que cero'
  }

  const weight = blankToNull(fields.weight)
  if (weight != null) {
    const number = Number(weight.replace(',', '.'))
    if (!WEIGHT.test(weight) || number <= 0 || number > MAX_WEIGHT) {
      errors.weight = 'El peso debe ser mayor que 0 y como máximo 999,99 kg, con hasta 2 decimales'
    }
  }
  return errors
}

/** Canonical text built from valid form fields (see validateResultFields). */
export function buildResult(type, fields) {
  let text
  if (type === 'FOR_TIME') {
    text = formatTime(Number(fields.minutes), Number(fields.seconds))
  } else if (type === 'AMRAP') {
    text = `${Number(fields.rounds)}+${Number(blankToNull(fields.reps) ?? 0)}`
  } else {
    text = String(Number(fields.rounds))
  }
  const weight = blankToNull(fields.weight)
  return weight == null ? text : `${text} @ ${formatWeight(Number(weight.replace(',', '.')))}kg`
}

/** Form fields that reproduce a stored result (to edit it). */
export function resultToFields(type, text) {
  const empty = { minutes: '', seconds: '', rounds: '', reps: '', weight: '' }
  if (!text) return empty
  try {
    const parsed = parseResult(type, text)
    return {
      minutes: parsed.minutes != null ? String(parsed.minutes) : '',
      seconds: parsed.seconds != null ? String(parsed.seconds).padStart(2, '0') : '',
      rounds: parsed.rounds != null ? String(parsed.rounds) : '',
      reps: parsed.reps != null ? String(parsed.reps) : '',
      weight: parsed.weight != null ? formatWeight(parsed.weight) : '',
    }
  } catch {
    return empty
  }
}

/** Human-readable value of a score: mm:ss, R+r or R. */
export function formatScore(type, score) {
  if (type === 'FOR_TIME') {
    return formatSeconds(score)
  }
  if (type === 'AMRAP') {
    return `${Math.floor(score / 1000)}+${score % 1000}`
  }
  return String(score)
}

/** Whether `candidate` beats `reference`, both scores of the type (mirror of ScoreKind.isBetter in wod-service). */
export function isBetterScore(type, candidate, reference) {
  return type === 'FOR_TIME' ? candidate < reference : candidate > reference
}

/** 330 -> "05:30". */
export function formatSeconds(totalSeconds) {
  const safe = Math.max(0, Math.round(totalSeconds))
  return formatTime(Math.floor(safe / 60), safe % 60)
}

/** Weight without trailing zeros: 42.50 -> "42.5", 40 -> "40". */
export function formatWeight(weight) {
  return String(Number(Number(weight).toFixed(2)))
}

function formatTime(minutes, seconds) {
  return `${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`
}

function blankToNull(value) {
  if (value == null) return null
  const text = String(value).trim()
  return text === '' ? null : text
}
