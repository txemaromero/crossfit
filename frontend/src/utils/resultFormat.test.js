import { describe, expect, it } from 'vitest'
import {
  buildResult,
  formatScore,
  formatSeconds,
  formatWeight,
  isBetterScore,
  parseResult,
  ResultFormatError,
  resultToFields,
  validateResultFields,
} from './resultFormat'

describe('parseResult', () => {
  describe('FOR_TIME', () => {
    it.each([
      ['05:30', '05:30', 330],
      ['42:07', '42:07', 2527],
      ['5:30', '05:30', 330],
      ['00:01', '00:01', 1],
      ['125:00', '125:00', 7500],
      ['9999:59', '9999:59', 599999],
      [' 03:15 ', '03:15', 195],
    ])('%s -> %s (%i s)', (input, text, score) => {
      const parsed = parseResult('FOR_TIME', input)
      expect(parsed.text).toBe(text)
      expect(parsed.score).toBe(score)
      expect(parsed.weight).toBeNull()
    })

    it.each([
      '5',
      '05:60',
      '05:3',
      '05:300',
      '-05:30',
      '05.30',
      '12+5',
      '10000:00',
      ':30',
      '05:30:00',
    ])('rejects %s', (input) => {
      expect(() => parseResult('FOR_TIME', input)).toThrow(/mm:ss/)
    })

    it('rejects a zero time', () => {
      expect(() => parseResult('FOR_TIME', '00:00')).toThrow('El resultado debe ser mayor que cero')
    })
  })

  describe('AMRAP', () => {
    it.each([
      ['12+5', '12+5', 12005],
      ['8+0', '8+0', 8000],
      ['0+15', '0+15', 15],
      [' 12 + 5 ', '12+5', 12005],
      ['007+03', '7+3', 7003],
      ['20+999', '20+999', 20999],
    ])('%s -> %s (%i)', (input, text, score) => {
      const parsed = parseResult('AMRAP', input)
      expect(parsed.text).toBe(text)
      expect(parsed.score).toBe(score)
    })

    it('ranks more rounds above more reps', () => {
      expect(parseResult('AMRAP', '12+0').score).toBeGreaterThan(
        parseResult('AMRAP', '11+999').score,
      )
    })

    it.each(['12', '12+', '+5', '12+1000', '12-5', '12+5+1', '05:30', 'doce+5'])(
      'rejects %s',
      (input) => {
        expect(() => parseResult('AMRAP', input)).toThrow(/rondas\+repeticiones/)
      },
    )

    it('rejects 0+0', () => {
      expect(() => parseResult('AMRAP', '0+0')).toThrow(ResultFormatError)
    })
  })

  describe('EMOM', () => {
    it.each([
      ['10', '10'],
      ['1', '1'],
      ['010', '10'],
      [' 30 ', '30'],
    ])('%s -> %s', (input, text) => {
      expect(parseResult('EMOM', input)).toMatchObject({ text, score: Number(text) })
    })

    it.each(['10+2', '05:30', 'diez', '-3', '1.5', '10000'])('rejects %s', (input) => {
      expect(() => parseResult('EMOM', input)).toThrow(/rondas completadas/)
    })

    it('rejects zero rounds', () => {
      expect(() => parseResult('EMOM', '0')).toThrow(ResultFormatError)
    })
  })

  describe('load suffix', () => {
    it.each([
      ['FOR_TIME', '05:30 @ 43kg', '05:30 @ 43kg', 43],
      ['FOR_TIME', '5:30@43KG', '05:30 @ 43kg', 43],
      ['AMRAP', '12+5 @ 42.5kg', '12+5 @ 42.5kg', 42.5],
      ['AMRAP', '12+5 @ 42,50 kg', '12+5 @ 42.5kg', 42.5],
      ['EMOM', '10 @ 40kg', '10 @ 40kg', 40],
      ['EMOM', '10 @ 40.00kg', '10 @ 40kg', 40],
      ['EMOM', '10 @ 0.5kg', '10 @ 0.5kg', 0.5],
      ['EMOM', '10 @ 999.99kg', '10 @ 999.99kg', 999.99],
    ])('%s: %s -> %s', (type, input, text, weight) => {
      const parsed = parseResult(type, input)
      expect(parsed.text).toBe(text)
      expect(parsed.weight).toBe(weight)
    })

    it.each([
      '05:30 @',
      '05:30 @ kg',
      '05:30 @ 43',
      '05:30 @ 43lb',
      '05:30 @ 1000kg',
      '05:30 @ 43.555kg',
      '05:30 @ -4kg',
      '@ 43kg 05:30',
      '@ 43kg',
    ])('rejects %s', (input) => {
      expect(() => parseResult('FOR_TIME', input)).toThrow(ResultFormatError)
    })

    it('rejects a zero load', () => {
      expect(() => parseResult('FOR_TIME', '05:30 @ 0kg')).toThrow('mayor que 0 kg')
    })
  })

  it.each([null, undefined, '', '   '])('requires a value (%s)', (input) => {
    expect(() => parseResult('FOR_TIME', input)).toThrow('El resultado es obligatorio')
  })

  it('rejects an unknown type', () => {
    expect(() => parseResult('CHIPPER', '10')).toThrow(/desconocido/)
  })
})

describe('validateResultFields', () => {
  it('accepts a complete For Time result', () => {
    expect(validateResultFields('FOR_TIME', { minutes: '4', seconds: '05', weight: '' })).toEqual(
      {},
    )
  })

  it('requires minutes and seconds in range', () => {
    expect(validateResultFields('FOR_TIME', { minutes: '', seconds: '75' })).toEqual({
      minutes: 'Minutos es obligatorio',
      seconds: 'Segundos debe ser un número entero entre 0 y 59',
    })
  })

  it('rejects decimals and negative numbers', () => {
    expect(validateResultFields('EMOM', { rounds: '2.5' })).toHaveProperty('rounds')
    expect(validateResultFields('AMRAP', { rounds: '-1', reps: '3' })).toHaveProperty('rounds')
  })

  it('treats empty AMRAP reps as zero', () => {
    expect(validateResultFields('AMRAP', { rounds: '12', reps: '' })).toEqual({})
    expect(validateResultFields('AMRAP', { rounds: '12', reps: '1000' })).toHaveProperty('reps')
  })

  it('reports a zero result on the whole result', () => {
    expect(validateResultFields('FOR_TIME', { minutes: '0', seconds: '00' })).toEqual({
      result: 'El resultado debe ser mayor que cero',
    })
    expect(validateResultFields('EMOM', { rounds: '0' })).toHaveProperty('result')
  })

  it.each(['0', '-5', '1000', '42.555', 'abc'])('rejects the load %s', (weight) => {
    expect(validateResultFields('EMOM', { rounds: '10', weight })).toHaveProperty('weight')
  })

  it.each(['43', '42.5', '42,5', '999.99'])('accepts the load %s', (weight) => {
    expect(validateResultFields('EMOM', { rounds: '10', weight })).toEqual({})
  })
})

describe('buildResult', () => {
  it.each([
    ['FOR_TIME', { minutes: '4', seconds: '5' }, '04:05'],
    ['FOR_TIME', { minutes: '125', seconds: '0', weight: '43' }, '125:00 @ 43kg'],
    ['AMRAP', { rounds: '12', reps: '' }, '12+0'],
    ['AMRAP', { rounds: '012', reps: '5', weight: '42,50' }, '12+5 @ 42.5kg'],
    ['EMOM', { rounds: '10', weight: ' ' }, '10'],
  ])('%s %o -> %s', (type, fields, expected) => {
    const text = buildResult(type, fields)
    expect(text).toBe(expected)
    expect(parseResult(type, text).text).toBe(text)
  })
})

describe('resultToFields', () => {
  it('splits a stored result into form fields', () => {
    expect(resultToFields('FOR_TIME', '04:05 @ 40kg')).toEqual({
      minutes: '4',
      seconds: '05',
      rounds: '',
      reps: '',
      weight: '40',
    })
    expect(resultToFields('AMRAP', '12+5')).toMatchObject({ rounds: '12', reps: '5', weight: '' })
  })

  it('returns empty fields for missing or invalid results', () => {
    expect(resultToFields('EMOM', '')).toEqual(resultToFields('EMOM', 'basura'))
    expect(resultToFields('EMOM', null).rounds).toBe('')
  })
})

describe('formatting', () => {
  it('formats scores per type', () => {
    expect(formatScore('FOR_TIME', 330)).toBe('05:30')
    expect(formatScore('AMRAP', 12005)).toBe('12+5')
    expect(formatScore('EMOM', 10)).toBe('10')
  })

  it('formats seconds and weights', () => {
    expect(formatSeconds(7500)).toBe('125:00')
    expect(formatSeconds(-3)).toBe('00:00')
    expect(formatWeight('42.50')).toBe('42.5')
    expect(formatWeight(40)).toBe('40')
    expect(formatWeight(0.05)).toBe('0.05')
  })
})

describe('isBetterScore', () => {
  it.each([
    ['FOR_TIME', 280, 290, true],
    ['FOR_TIME', 300, 290, false],
    ['AMRAP', 12005, 12003, true],
    ['AMRAP', 11999, 12000, false],
    ['EMOM', 11, 10, true],
    ['EMOM', 9, 10, false],
  ])('%s: %i against %i -> %s', (type, candidate, reference, better) => {
    expect(isBetterScore(type, candidate, reference)).toBe(better)
  })

  it('does not count a tie as better', () => {
    expect(isBetterScore('FOR_TIME', 290, 290)).toBe(false)
    expect(isBetterScore('AMRAP', 12005, 12005)).toBe(false)
  })
})
