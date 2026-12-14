import { describe, expect, it } from 'vitest'
import { benchmarkFeedback, liftFeedback } from './personalBest'

describe('liftFeedback', () => {
  it('celebrates a lift heavier than the previous best, with the improvement', () => {
    expect(liftFeedback('Peso muerto', 155.5, 150)).toEqual({
      record: true,
      message: '¡Nuevo PR en Peso muerto! 155.5 kg (+5.5 kg)',
    })
  })

  it('accepts the best weight as the API sends it', () => {
    expect(liftFeedback('Snatch', 70.1, '70.00').message).toBe(
      '¡Nuevo PR en Snatch! 70.1 kg (+0.1 kg)',
    )
  })

  it('does not count a tie or a lighter lift as a record', () => {
    expect(liftFeedback('Peso muerto', 150, 150)).toEqual({
      record: false,
      message: 'Marca registrada en Peso muerto',
    })
    expect(liftFeedback('Peso muerto', 140, 150).record).toBe(false)
  })

  it('treats the first lift of an exercise as a first mark', () => {
    expect(liftFeedback('Clean', 80, undefined)).toEqual({
      record: false,
      message: 'Primera marca en Clean: 80 kg',
    })
  })
})

describe('benchmarkFeedback', () => {
  const FRAN = {
    name: 'Fran',
    type: 'FOR_TIME',
    myBest: { result: '04:50', score: 290 },
  }
  const CINDY = {
    name: 'Cindy',
    type: 'AMRAP',
    myBest: { result: '20+5', score: 20005 },
  }

  it('celebrates a faster time in a For Time benchmark', () => {
    expect(benchmarkFeedback(FRAN, { result: '04:40', score: 280 })).toEqual({
      record: true,
      message: '¡Nuevo PR en Fran! 04:40 (antes, 04:50)',
    })
  })

  it('celebrates more rounds and reps in an AMRAP', () => {
    expect(benchmarkFeedback(CINDY, { result: '21+0', score: 21000 }).record).toBe(true)
    expect(benchmarkFeedback(CINDY, { result: '19+10', score: 19010 }).record).toBe(false)
  })

  it('does not count a slower time or a tie as a record', () => {
    expect(benchmarkFeedback(FRAN, { result: '05:00', score: 300 })).toEqual({
      record: false,
      message: 'Resultado registrado',
    })
    expect(benchmarkFeedback(FRAN, { result: '04:50 @ 43kg', score: 290 }).record).toBe(false)
  })

  it('treats the first result of a benchmark as a first mark', () => {
    expect(benchmarkFeedback({ ...FRAN, myBest: null }, { result: '05:30', score: 330 })).toEqual({
      record: false,
      message: 'Primer resultado en Fran: 05:30',
    })
  })
})
