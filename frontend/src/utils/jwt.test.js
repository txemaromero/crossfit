import { describe, expect, it } from 'vitest'
import { fakeJwt } from '@/test/jwt'
import { decodeJwt, expiresAtMillis } from './jwt'

describe('jwt', () => {
  it('decodes the payload, including non-ASCII characters', () => {
    const token = fakeJwt({ sub: '7', name: 'Ana María Núñez', role: 'ADMIN', exp: 1_900_000_000 })

    expect(decodeJwt(token)).toEqual({
      sub: '7',
      name: 'Ana María Núñez',
      role: 'ADMIN',
      exp: 1_900_000_000,
    })
    expect(expiresAtMillis(token)).toBe(1_900_000_000_000)
  })

  it.each([null, 42, 'abc', 'a.b', 'a.@@@.c', `${btoa('{}')}.${btoa('"texto"')}.x`])(
    'returns null for malformed tokens (%s)',
    (token) => {
      expect(decodeJwt(token)).toBeNull()
    },
  )

  it('has no expiry without exp claim', () => {
    expect(expiresAtMillis(fakeJwt({ sub: '1' }))).toBeNull()
  })
})
