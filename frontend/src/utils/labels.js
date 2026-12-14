/** Spanish labels for the API enumerations. */

export const WOD_TYPE_LABELS = Object.freeze({
  FOR_TIME: 'For Time',
  AMRAP: 'AMRAP',
  EMOM: 'EMOM',
})

export const EXERCISE_LABELS = Object.freeze({
  BACK_SQUAT: 'Sentadilla trasera',
  FRONT_SQUAT: 'Sentadilla frontal',
  DEADLIFT: 'Peso muerto',
  BENCH_PRESS: 'Press de banca',
  STRICT_PRESS: 'Press estricto',
  PUSH_PRESS: 'Push press',
  PUSH_JERK: 'Push jerk',
  SPLIT_JERK: 'Split jerk',
  CLEAN: 'Cargada (clean)',
  SNATCH: 'Arrancada (snatch)',
  CLEAN_AND_JERK: 'Dos tiempos (clean & jerk)',
  OVERHEAD_SQUAT: 'Sentadilla overhead',
})

export const PROPOSAL_STATUS_LABELS = Object.freeze({
  PENDING: 'Pendiente',
  APPROVED: 'Aprobada',
  REJECTED: 'Rechazada',
})

export const ROLE_LABELS = Object.freeze({
  USER: 'Atleta',
  ADMIN: 'Administrador',
})

/** Label of `key` in `labels`, or the key itself when unknown. */
export function labelOf(labels, key) {
  return key == null ? '' : (labels[key] ?? String(key))
}

/** Options for a <select>, in declaration order. */
export function optionsOf(labels) {
  return Object.entries(labels).map(([value, label]) => ({ value, label }))
}
