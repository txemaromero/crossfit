import { data, http } from './client'

export function getProfile() {
  return data(http.get('/users/me'))
}

/** @param {{name, weight, height}} payload */
export function updateProfile(payload) {
  return data(http.put('/users/me', payload))
}

/** @param {{currentPassword, newPassword}} payload */
export function changePassword(payload) {
  return data(http.put('/users/me/password', payload))
}

/** @param {{q?, page?, size?, sort?}} params */
export function listUsers(params) {
  return data(http.get('/admin/users', { params }))
}

/** Every user, walking through all the pages (used to show the authors of the proposals). */
export async function listAllUsers() {
  const users = []
  let page = 0
  let last = false
  while (!last) {
    const response = await listUsers({ page, size: 100, sort: 'id' })
    users.push(...response.content)
    last = response.last || response.content.length === 0
    page += 1
  }
  return users
}

/** @param {{email, password, name, weight?, height?, role}} payload */
export function createUser(payload) {
  return data(http.post('/admin/users', payload))
}

/** @param {{name, weight?, height?, role}} payload */
export function updateUser(id, payload) {
  return data(http.put(`/admin/users/${id}`, payload))
}

export function deleteUser(id) {
  return data(http.delete(`/admin/users/${id}`))
}
