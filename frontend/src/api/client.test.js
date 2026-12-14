import { AxiosError } from 'axios'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError, configureClient, data, http, toApiError, withoutBlank } from './client'

function respondWith(status, body) {
  http.defaults.adapter = async (config) => {
    const response = { status, data: body, headers: {}, config, statusText: '' }
    if (status >= 400) {
      throw new AxiosError('Request failed', 'ERR_BAD_RESPONSE', config, null, response)
    }
    return response
  }
}

describe('api client', () => {
  const originalAdapter = http.defaults.adapter
  let onUnauthorized

  beforeEach(() => {
    onUnauthorized = vi.fn()
    configureClient({ getToken: () => 'token-123', onUnauthorized })
  })

  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('sends the session token and returns the body', async () => {
    let headers
    http.defaults.adapter = async (config) => {
      headers = config.headers
      return { status: 200, data: { ok: true }, headers: {}, config, statusText: 'OK' }
    }

    await expect(data(http.get('/wods/today'))).resolves.toEqual({ ok: true })
    expect(headers.Authorization).toBe('Bearer token-123')
  })

  it('does not send a header without session', async () => {
    configureClient({ getToken: () => null, onUnauthorized })
    let headers
    http.defaults.adapter = async (config) => {
      headers = config.headers
      return { status: 200, data: {}, headers: {}, config, statusText: 'OK' }
    }

    await http.get('/benchmarks')
    expect(headers.Authorization).toBeUndefined()
  })

  it('turns a ProblemDetail into an ApiError with field errors', async () => {
    respondWith(400, {
      title: 'Datos no válidos',
      status: 400,
      detail: 'La petición contiene campos no válidos',
      errors: { email: 'El email no tiene un formato válido' },
    })

    const error = await http.post('/auth/register', {}).catch((e) => e)

    expect(error).toBeInstanceOf(ApiError)
    expect(error.status).toBe(400)
    expect(error.message).toBe('La petición contiene campos no válidos')
    expect(error.title).toBe('Datos no válidos')
    expect(error.fieldErrors).toEqual({ email: 'El email no tiene un formato válido' })
    expect(error.code).toBe('')
  })

  it('keeps the code of the errors the interface must tell apart', async () => {
    respondWith(403, {
      title: 'Email sin confirmar',
      detail: 'Confirma tu email con el enlace que te hemos enviado antes de iniciar sesión',
      code: 'EMAIL_NOT_VERIFIED',
    })

    const error = await http.post('/auth/login', {}).catch((e) => e)

    expect(error.code).toBe('EMAIL_NOT_VERIFIED')
    expect(onUnauthorized).not.toHaveBeenCalled()
  })

  it('ends the session on a 401 of a protected call', async () => {
    respondWith(401, { title: 'No autenticado', detail: 'Se requiere un token de acceso válido' })

    await expect(http.get('/users/me')).rejects.toMatchObject({ status: 401 })
    expect(onUnauthorized).toHaveBeenCalledOnce()
  })

  it('keeps the session on a failed login', async () => {
    respondWith(401, { detail: 'Email o contraseña incorrectos' })

    await expect(http.post('/auth/login', {})).rejects.toThrow('Email o contraseña incorrectos')
    expect(onUnauthorized).not.toHaveBeenCalled()
  })

  it.each([
    [403, {}, 'No tienes permisos para realizar esta operación.'],
    [
      409,
      { detail: 'Ya existe una cuenta con el email ana@box.es' },
      'Ya existe una cuenta con el email ana@box.es',
    ],
    [
      429,
      { title: 'Demasiadas peticiones', detail: 'Demasiados intentos seguidos. Espera un minuto.' },
      'Demasiados intentos seguidos. Espera un minuto.',
    ],
    [
      429,
      '<html>429</html>',
      'Demasiadas peticiones seguidas. Espera un momento y vuelve a intentarlo.',
    ],
    [502, 'Bad Gateway', 'Un servicio interno no está disponible. Inténtalo de nuevo más tarde.'],
    [500, null, 'Se ha producido un error en el servidor. Inténtalo de nuevo más tarde.'],
    [418, {}, 'No se ha podido completar la operación.'],
  ])('gives a readable message for %i', async (status, body, message) => {
    respondWith(status, body)

    await expect(http.get('/x')).rejects.toThrow(message)
  })

  it('explains network errors and timeouts', () => {
    expect(toApiError(new AxiosError('Network Error', 'ERR_NETWORK'))).toMatchObject({
      status: 0,
      message: expect.stringContaining('No se puede conectar'),
    })
    expect(toApiError(new AxiosError('timeout', 'ECONNABORTED')).message).toContain(
      'tarda demasiado',
    )
    const existing = new ApiError({ status: 404, message: 'x' })
    expect(toApiError(existing)).toBe(existing)
  })

  it('drops empty query parameters', () => {
    expect(withoutBlank({ from: '', to: null, type: 'AMRAP', page: 0 })).toEqual({
      type: 'AMRAP',
      page: 0,
    })
    expect(withoutBlank()).toEqual({})
  })
})
