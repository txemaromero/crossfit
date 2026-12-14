import { data, http, withoutBlank } from './client'

/** @param {{from?, to?, type?, page?, size?, sort?}} params */
export function listWods(params) {
  return data(http.get('/wods', { params: withoutBlank(params) }))
}

export function getTodayWods() {
  return data(http.get('/wods/today'))
}

export function getWod(id) {
  return data(http.get(`/wods/${id}`))
}

/** @param {{name, description, type, date, approved}} payload */
export function createWod(payload) {
  return data(http.post('/wods', payload))
}

export function updateWod(id, payload) {
  return data(http.put(`/wods/${id}`, payload))
}

export function deleteWod(id) {
  return data(http.delete(`/wods/${id}`))
}
