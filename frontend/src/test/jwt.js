/** Unsigned JWT with the given claims, enough for the client (which never verifies signatures). */
export function fakeJwt(claims) {
  const encode = (value) =>
    btoa(String.fromCharCode(...new TextEncoder().encode(JSON.stringify(value))))
      .replace(/\+/g, '-')
      .replace(/\//g, '_')
      .replace(/=+$/, '')
  return `${encode({ alg: 'HS256', typ: 'JWT' })}.${encode(claims)}.firma`
}

/** Token that expires `seconds` from now. */
export function tokenExpiringIn(seconds, claims = {}) {
  return fakeJwt({
    sub: '5',
    role: 'USER',
    ...claims,
    exp: Math.floor(Date.now() / 1000) + seconds,
  })
}
