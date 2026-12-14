import { data, http } from './client'

export function listExercises() {
  return data(http.get('/exercises'))
}

/** My lifts, oldest first, optionally of one exercise. */
export function listMyRecords(exercise) {
  return data(http.get('/personal-records/me', { params: exercise ? { exercise } : {} }))
}

/** My heaviest lift per exercise. */
export function listMyBestRecords() {
  return data(http.get('/personal-records/me/best'))
}

/** @param {{exercise, weight}} payload */
export function createRecord(payload) {
  return data(http.post('/personal-records', payload))
}

export function updateRecord(id, payload) {
  return data(http.put(`/personal-records/${id}`, payload))
}

export function deleteRecord(id) {
  return data(http.delete(`/personal-records/${id}`))
}
