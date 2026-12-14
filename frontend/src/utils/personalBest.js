import { formatWeight, isBetterScore } from './resultFormat'

/**
 * "¡Nuevo PR!" notices, computed with the best marks the views already have: the best lift per exercise
 * (`/personal-records/me/best`) and the best result of the benchmark (`myBest`). A tie is not a new record: the API
 * keeps the earliest mark as the best one.
 *
 * Each function returns `{record, message}`: `record` is true only when the new mark beats the previous best.
 */

/**
 * @param {string} exerciseLabel name of the exercise shown to the athlete
 * @param {number} weight new lift in kg
 * @param {number|string|null|undefined} previousBest heaviest lift of the exercise before this one
 */
export function liftFeedback(exerciseLabel, weight, previousBest) {
  if (previousBest == null) {
    return {
      record: false,
      message: `Primera marca en ${exerciseLabel}: ${formatWeight(weight)} kg`,
    }
  }
  const previous = Number(previousBest)
  if (weight > previous) {
    return {
      record: true,
      message: `¡Nuevo PR en ${exerciseLabel}! ${formatWeight(weight)} kg (+${formatWeight(weight - previous)} kg)`,
    }
  }
  return { record: false, message: `Marca registrada en ${exerciseLabel}` }
}

/**
 * @param {{name: string, type: string, myBest: {result: string, score: number}|null}} benchmark as it was before
 *   registering the result
 * @param {{result: string, score: number}} created the registered result, as returned by the API
 */
export function benchmarkFeedback(benchmark, created) {
  const previous = benchmark.myBest
  if (previous == null) {
    return { record: false, message: `Primer resultado en ${benchmark.name}: ${created.result}` }
  }
  if (isBetterScore(benchmark.type, created.score, previous.score)) {
    return {
      record: true,
      message: `¡Nuevo PR en ${benchmark.name}! ${created.result} (antes, ${previous.result})`,
    }
  }
  return { record: false, message: 'Resultado registrado' }
}
