import { describe, expect, it } from 'vitest'
import {
  toOptionalNumber,
  validateLogin,
  validatePasswordChange,
  validatePersonalRecord,
  validateProfile,
  validateRegistration,
  validateUser,
  validateWorkout,
} from './validation'

const validRegistration = {
  name: 'Ana',
  email: 'ana@box.es',
  password: 'secreto123',
  passwordConfirmation: 'secreto123',
  weight: '',
  height: '',
}

describe('validation', () => {
  it('validates the login form', () => {
    expect(validateLogin({ email: 'ana@box.es', password: 'x' })).toEqual({})
    expect(validateLogin({ email: '', password: '' })).toEqual({
      email: 'El email es obligatorio',
      password: 'La contraseña es obligatoria',
    })
    expect(validateLogin({ email: 'ana@box', password: 'x' })).toEqual({
      email: 'El email no tiene un formato válido',
    })
  })

  it('validates the registration form', () => {
    expect(validateRegistration(validRegistration)).toEqual({})
    expect(
      validateRegistration({
        ...validRegistration,
        name: ' ',
        password: 'corta',
        weight: '-2',
        height: '301',
      }),
    ).toEqual({
      name: 'El nombre es obligatorio',
      password: 'La contraseña debe tener entre 8 y 72 caracteres',
      weight: 'El peso debe ser mayor que 0 y como máximo 500 kg',
      height: 'La altura debe ser mayor que 0 y como máximo 300 cm',
    })
    expect(
      validateRegistration({ ...validRegistration, passwordConfirmation: 'otra12345' }),
    ).toEqual({
      passwordConfirmation: 'Las contraseñas no coinciden',
    })
    expect(validateRegistration({ ...validRegistration, name: 'x'.repeat(121) })).toHaveProperty(
      'name',
    )
    expect(validateRegistration({ ...validRegistration, weight: '72,5', height: '180' })).toEqual(
      {},
    )
  })

  it('validates profile and password change', () => {
    expect(validateProfile({ name: 'Ana', weight: '60', height: '' })).toEqual({})
    expect(validateProfile({ name: '', weight: 'mucho', height: '' })).toEqual({
      name: 'El nombre es obligatorio',
      weight: 'El peso debe ser mayor que 0 y como máximo 500 kg',
    })
    expect(
      validatePasswordChange({
        currentPassword: '',
        newPassword: 'nueva1234',
        newPasswordConfirmation: 'nueva12345',
      }),
    ).toEqual({
      currentPassword: 'La contraseña actual es obligatoria',
      newPasswordConfirmation: 'Las contraseñas no coinciden',
    })
  })

  it('only requires e-mail and password when an administrator creates a user', () => {
    const user = { name: 'Coach', email: '', password: '', role: 'ADMIN', weight: '', height: '' }
    expect(validateUser(user, { creating: false })).toEqual({})
    expect(validateUser(user, { creating: true })).toEqual({
      email: 'El email es obligatorio',
      password: 'La contraseña es obligatoria',
    })
    expect(validateUser({ ...user, role: '' }, { creating: false })).toEqual({
      role: 'El rol es obligatorio',
    })
  })

  it('validates WODs, benchmarks and proposals', () => {
    const wod = { name: 'Fran', description: '21-15-9', type: 'FOR_TIME', date: '2026-03-21' }
    expect(validateWorkout(wod, { requireDate: true })).toEqual({})
    expect(
      validateWorkout(
        { name: '', description: ' ', type: 'CHIPPER', date: '' },
        { requireDate: true },
      ),
    ).toEqual({
      name: 'El nombre es obligatorio',
      description: 'La descripción es obligatoria',
      type: 'El tipo es obligatorio',
      date: 'La fecha es obligatoria',
    })
    expect(validateWorkout({ ...wod, description: 'x'.repeat(5001) })).toHaveProperty('description')
  })

  it('validates personal records', () => {
    expect(validatePersonalRecord({ exercise: 'DEADLIFT', weight: '152,5' })).toEqual({})
    expect(validatePersonalRecord({ exercise: '', weight: '' })).toEqual({
      exercise: 'El ejercicio es obligatorio',
      weight: 'El peso es obligatorio',
    })
    expect(validatePersonalRecord({ exercise: 'SNATCH', weight: '100.555' })).toHaveProperty(
      'weight',
    )
  })

  it('converts optional decimals', () => {
    expect(toOptionalNumber('')).toBeNull()
    expect(toOptionalNumber(' 72,5 ')).toBe(72.5)
  })
})
