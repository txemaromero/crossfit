import { data, http } from './client'

/** @returns {Promise<{accessToken: string, tokenType: string, expiresIn: number, user: object}>} */
export function login(email, password) {
  return data(http.post('/auth/login', { email, password }))
}

/**
 * Creates an athlete account, still unverified: the e-mail carries the link to confirm it.
 *
 * @param {{email, password, name, weight?, height?}} payload
 */
export function register(payload) {
  return data(http.post('/auth/register', payload))
}

/** Confirms the e-mail with the token of the link of the e-mail. */
export async function verifyEmail(token) {
  await http.post('/auth/verify-email', { token })
}

/** Asks for a new link. The answer is the same whether the account exists or not. */
export async function resendVerification(email) {
  await http.post('/auth/resend-verification', { email })
}
