/**
 * Reads the payload of a JWT without verifying it (the backend verifies every request). Only used to know when the
 * session expires.
 *
 * @returns {object|null} claims, or null when the token is malformed
 */
export function decodeJwt(token) {
  if (typeof token !== 'string') return null
  const parts = token.split('.')
  if (parts.length !== 3) return null
  try {
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/')
    const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=')
    const bytes = Uint8Array.from(atob(padded), (char) => char.charCodeAt(0))
    const payload = JSON.parse(new TextDecoder().decode(bytes))
    return payload && typeof payload === 'object' ? payload : null
  } catch {
    return null
  }
}

/** Expiry of the token in epoch milliseconds, or null when it has no `exp` claim. */
export function expiresAtMillis(token) {
  const payload = decodeJwt(token)
  return typeof payload?.exp === 'number' ? payload.exp * 1000 : null
}
