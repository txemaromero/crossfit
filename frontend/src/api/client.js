import axios from 'axios'

/**
 * HTTP client of the SPA. Every request goes to /api (Nginx in production, the Vite proxy in development), carries
 * the session token and turns error responses (RFC 7807 ProblemDetail) into an ApiError with Spanish messages.
 */
export const http = axios.create({
  baseURL: '/api',
  timeout: 15000,
  headers: { Accept: 'application/json' },
})

/** Error of an API call, ready to be shown to the user. */
export class ApiError extends Error {
  /**
   * @param {object} options
   * @param {number} options.status HTTP status (0 when the server could not be reached)
   * @param {string} options.message readable message
   * @param {string} [options.title] ProblemDetail title
   * @param {Record<string, string>} [options.fieldErrors] message per request field
   * @param {string} [options.code] machine-readable reason, e.g. EMAIL_NOT_VERIFIED
   */
  constructor({ status, message, title = '', fieldErrors = {}, code = '' }) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.title = title
    this.fieldErrors = fieldErrors
    this.code = code
  }
}

const DEFAULT_MESSAGES = {
  400: 'La petición no es válida. Revisa los datos introducidos.',
  401: 'Tu sesión no es válida o ha caducado. Inicia sesión de nuevo.',
  403: 'No tienes permisos para realizar esta operación.',
  404: 'El recurso solicitado no existe.',
  409: 'La operación entra en conflicto con los datos actuales.',
  429: 'Demasiadas peticiones seguidas. Espera un momento y vuelve a intentarlo.',
  502: 'Un servicio interno no está disponible. Inténtalo de nuevo más tarde.',
  503: 'El servicio no está disponible en este momento. Inténtalo de nuevo más tarde.',
}

const AUTH_PATHS = ['/auth/']

const handlers = {
  getToken: () => null,
  onUnauthorized: () => {},
}

/**
 * Connects the client with the session without importing the store (avoids circular dependencies).
 *
 * @param {{getToken: () => string|null, onUnauthorized: () => void}} options
 */
export function configureClient({ getToken, onUnauthorized }) {
  handlers.getToken = getToken
  handlers.onUnauthorized = onUnauthorized
}

/** Converts an Axios error into an ApiError. */
export function toApiError(error) {
  if (error instanceof ApiError) return error
  const response = error?.response
  if (!response) {
    const timedOut = error?.code === 'ECONNABORTED' || error?.code === 'ETIMEDOUT'
    return new ApiError({
      status: 0,
      message: timedOut
        ? 'El servidor tarda demasiado en responder. Inténtalo de nuevo.'
        : 'No se puede conectar con el servidor. Comprueba tu conexión e inténtalo de nuevo.',
    })
  }
  const problem = response.data && typeof response.data === 'object' ? response.data : {}
  const fieldErrors =
    problem.errors && typeof problem.errors === 'object' && !Array.isArray(problem.errors)
      ? problem.errors
      : {}
  const status = response.status
  const message =
    problem.detail ||
    problem.title ||
    DEFAULT_MESSAGES[status] ||
    (status >= 500
      ? 'Se ha producido un error en el servidor. Inténtalo de nuevo más tarde.'
      : 'No se ha podido completar la operación.')
  const code = typeof problem.code === 'string' ? problem.code : ''
  return new ApiError({ status, message, title: problem.title ?? '', fieldErrors, code })
}

function isAuthRequest(config) {
  return AUTH_PATHS.some((path) => config?.url?.startsWith(path))
}

http.interceptors.request.use((config) => {
  const token = handlers.getToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (response) => response,
  (error) => {
    const apiError = toApiError(error)
    if (apiError.status === 401 && !isAuthRequest(error.config)) {
      handlers.onUnauthorized()
    }
    return Promise.reject(apiError)
  },
)

/** Body of a successful response. */
export async function data(request) {
  const response = await request
  return response.data
}

/** Query parameters without empty values, so that optional filters are not sent. */
export function withoutBlank(params = {}) {
  return Object.fromEntries(
    Object.entries(params).filter(([, value]) => value !== '' && value != null),
  )
}
