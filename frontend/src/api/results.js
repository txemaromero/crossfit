import { data, http } from './client'

export function registerResult(wodId, result) {
  return data(http.post(`/wods/${wodId}/results`, { result }))
}

/** @param {{page?, size?, sort?}} params */
export function listMyResults(params) {
  return data(http.get('/results/me', { params }))
}

export function updateResult(id, result) {
  return data(http.put(`/results/${id}`, { result }))
}

export function deleteResult(id) {
  return data(http.delete(`/results/${id}`))
}
