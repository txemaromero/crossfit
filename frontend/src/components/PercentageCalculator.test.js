import { flushPromises, mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import PercentageCalculator from './PercentageCalculator.vue'

const BEST = [
  { id: 3, exercise: 'BACK_SQUAT', weight: 102, createdAt: '2026-03-10T19:30:00' },
  { id: 7, exercise: 'DEADLIFT', weight: 150, createdAt: '2026-03-12T19:30:00' },
]

function mountCalculator(props = {}) {
  const wrapper = mount(PercentageCalculator, {
    props: {
      exercises: ['BACK_SQUAT', 'DEADLIFT', 'SNATCH'],
      best: BEST,
      exercise: 'BACK_SQUAT',
      'onUpdate:exercise': (exercise) => wrapper.setProps({ exercise }),
      ...props,
    },
  })
  return wrapper
}

const loadOf = (wrapper, percent) =>
  wrapper
    .findAll('tbody tr')
    .find((row) => row.find('td').text() === `${percent} %`)
    .findAll('td')[1]
    .text()

describe('PercentageCalculator', () => {
  it('starts from the best lift and rounds the loads to 2,5 kg', () => {
    const wrapper = mountCalculator()

    expect(wrapper.find('input[name="one-rep-max"]').element.value).toBe('102')
    expect(wrapper.findAll('tbody tr')).toHaveLength(11)
    expect(loadOf(wrapper, 50)).toBe('50 kg')
    expect(loadOf(wrapper, 75)).toBe('77.5 kg')
    expect(loadOf(wrapper, 100)).toBe('102.5 kg')
  })

  it('changes the rounding and accepts another 1RM', async () => {
    const wrapper = mountCalculator()

    await wrapper.find('select[name="rounding"]').setValue('0')
    expect(loadOf(wrapper, 75)).toBe('76.5 kg')
    await wrapper.find('select[name="rounding"]').setValue('1')
    expect(loadOf(wrapper, 75)).toBe('77 kg')

    await wrapper.find('input[name="one-rep-max"]').setValue('110,5')
    expect(loadOf(wrapper, 100)).toBe('111 kg')
  })

  it('computes a custom percentage', async () => {
    const wrapper = mountCalculator()

    await wrapper.find('input[name="custom-percent"]').setValue('72,5')
    expect(wrapper.find('.custom-load').text()).toBe('El 72.5 % de 102 kg son 75 kg')

    await wrapper.find('input[name="custom-percent"]').setValue('200')
    expect(wrapper.text()).toContain('Introduce un porcentaje entre 1 y 150')
    expect(wrapper.find('.custom-load').exists()).toBe(false)
  })

  it('follows the selected exercise and its best lift', async () => {
    const wrapper = mountCalculator()

    await wrapper.find('select[name="calculator-exercise"]').setValue('DEADLIFT')
    await flushPromises()
    expect(wrapper.emitted('update:exercise')).toEqual([['DEADLIFT']])
    expect(wrapper.find('input[name="one-rep-max"]').element.value).toBe('150')

    await wrapper.setProps({ best: [BEST[0], { ...BEST[1], id: 8, weight: 155 }] })
    expect(wrapper.find('input[name="one-rep-max"]').element.value).toBe('155')
  })

  it('asks for a 1RM when the exercise has no mark and validates it', async () => {
    const wrapper = mountCalculator({ exercise: 'SNATCH' })

    expect(wrapper.find('input[name="one-rep-max"]').element.value).toBe('')
    expect(wrapper.text()).toContain('Aún no tienes marca en este ejercicio')
    expect(wrapper.text()).toContain('Introduce tu 1RM para ver las cargas')
    expect(wrapper.find('table').exists()).toBe(false)

    await wrapper.find('input[name="one-rep-max"]').setValue('abc')
    expect(wrapper.text()).toContain('Introduce un peso mayor que 0')
    expect(wrapper.find('table').exists()).toBe(false)

    await wrapper.find('input[name="one-rep-max"]').setValue('60')
    expect(loadOf(wrapper, 50)).toBe('30 kg')
  })
})
