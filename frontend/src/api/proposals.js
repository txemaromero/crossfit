import { data, http, withoutBlank } from './client'

/** @param {{name, description, type}} payload */
export function createProposal(payload) {
  return data(http.post('/proposals', payload))
}

export function listMyProposals() {
  return data(http.get('/proposals/me'))
}

/** @param {{status?, page?, size?, sort?}} params */
export function listProposals(params) {
  return data(http.get('/admin/proposals', { params: withoutBlank(params) }))
}

/** Approves the proposal and creates its WOD for `date` (today when omitted). */
export function approveProposal(id, date) {
  return data(http.post(`/admin/proposals/${id}/approve`, date ? { date } : {}))
}

export function rejectProposal(id) {
  return data(http.post(`/admin/proposals/${id}/reject`))
}
