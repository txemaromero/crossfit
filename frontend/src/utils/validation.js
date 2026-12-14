/**
 * Client-side validation of the forms. Mirrors the Bean Validation rules of the API so that most mistakes are
 * reported before sending; the API validates again and its field errors are shown the same way.
 * Every function returns an object with one message per invalid field (empty when valid).
 */

/** Same rule as ValidationPatterns.EMAIL in user-service: local part, "@" and a domain with a dot. */
export const EMAIL_PATTERN = /^[^@\s]+@[^@\s]+\.[^@\s]+$/

const blank = (value) => value == null || String(value).trim() === ''

function decimalInRange(value, { max, maxDecimals = 2 }) {
  const text = String(value).trim().replace(',', '.')
  const pattern = new RegExp(`^\\d+(\\.\\d{1,${maxDecimals}})?$`)
  return pattern.test(text) && Number(text) > 0 && Number(text) <= max
}

/** Number from an optional decimal input ("72,5" -> 72.5), or null when empty. */
export function toOptionalNumber(value) {
  return blank(value) ? null : Number(String(value).trim().replace(',', '.'))
}

export function validateEmail(email, errors) {
  if (blank(email)) {
    errors.email = 'El email es obligatorio'
  } else if (!EMAIL_PATTERN.test(email.trim()) || email.trim().length > 255) {
    errors.email = 'El email no tiene un formato válido'
  }
}

function validateName(name, errors) {
  if (blank(name)) {
    errors.name = 'El nombre es obligatorio'
  } else if (name.trim().length > 120) {
    errors.name = 'El nombre no puede superar 120 caracteres'
  }
}

function validateNewPassword(password, field, errors) {
  if (blank(password)) {
    errors[field] = 'La contraseña es obligatoria'
  } else if (password.length < 8 || password.length > 72) {
    errors[field] = 'La contraseña debe tener entre 8 y 72 caracteres'
  }
}

function validateBody(form, errors) {
  if (!blank(form.weight) && !decimalInRange(form.weight, { max: 500 })) {
    errors.weight = 'El peso debe ser mayor que 0 y como máximo 500 kg'
  }
  if (!blank(form.height) && !decimalInRange(form.height, { max: 300 })) {
    errors.height = 'La altura debe ser mayor que 0 y como máximo 300 cm'
  }
}

export function validateLogin(form) {
  const errors = {}
  validateEmail(form.email, errors)
  if (blank(form.password)) errors.password = 'La contraseña es obligatoria'
  return errors
}

export function validateRegistration(form) {
  const errors = {}
  validateName(form.name, errors)
  validateEmail(form.email, errors)
  validateNewPassword(form.password, 'password', errors)
  if (!errors.password && form.password !== form.passwordConfirmation) {
    errors.passwordConfirmation = 'Las contraseñas no coinciden'
  }
  validateBody(form, errors)
  return errors
}

export function validateProfile(form) {
  const errors = {}
  validateName(form.name, errors)
  validateBody(form, errors)
  return errors
}

export function validatePasswordChange(form) {
  const errors = {}
  if (blank(form.currentPassword)) errors.currentPassword = 'La contraseña actual es obligatoria'
  validateNewPassword(form.newPassword, 'newPassword', errors)
  if (!errors.newPassword && form.newPassword !== form.newPasswordConfirmation) {
    errors.newPasswordConfirmation = 'Las contraseñas no coinciden'
  }
  return errors
}

/** User form of the administrator; e-mail and password only when creating. */
export function validateUser(form, { creating }) {
  const errors = {}
  validateName(form.name, errors)
  if (creating) {
    validateEmail(form.email, errors)
    validateNewPassword(form.password, 'password', errors)
  }
  if (!['USER', 'ADMIN'].includes(form.role)) errors.role = 'El rol es obligatorio'
  validateBody(form, errors)
  return errors
}

/** WOD, benchmark and proposal forms share name, description and type. */
export function validateWorkout(form, { requireDate = false } = {}) {
  const errors = {}
  validateName(form.name, errors)
  if (blank(form.description)) {
    errors.description = 'La descripción es obligatoria'
  } else if (form.description.trim().length > 5000) {
    errors.description = 'La descripción no puede superar 5000 caracteres'
  }
  if (!['FOR_TIME', 'AMRAP', 'EMOM'].includes(form.type)) errors.type = 'El tipo es obligatorio'
  if (requireDate && blank(form.date)) errors.date = 'La fecha es obligatoria'
  return errors
}

export function validatePersonalRecord(form) {
  const errors = {}
  if (blank(form.exercise)) errors.exercise = 'El ejercicio es obligatorio'
  if (blank(form.weight)) {
    errors.weight = 'El peso es obligatorio'
  } else if (!decimalInRange(form.weight, { max: 999.99 })) {
    errors.weight = 'El peso debe ser mayor que 0, como máximo 999,99 kg y con hasta 2 decimales'
  }
  return errors
}
