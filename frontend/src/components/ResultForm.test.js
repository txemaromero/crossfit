import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import ResultForm from './ResultForm.vue'

function mountForm(props) {
  return mount(ResultForm, { props: { type: 'FOR_TIME', ...props } })
}

describe('ResultForm', () => {
  it('asks for minutes and seconds in a For Time WOD', async () => {
    const wrapper = mountForm()

    await wrapper.find('input[name="minutes"]').setValue('4')
    await wrapper.find('input[name="seconds"]').setValue('5')
    await wrapper.find('input[name="weight"]').setValue('42,5')
    expect(wrapper.text()).toContain('Se guardará como 04:05 @ 42.5kg')
    await wrapper.find('form').trigger('submit')

    expect(wrapper.emitted('submit')).toEqual([['04:05 @ 42.5kg']])
  })

  it('asks for rounds and extra reps in an AMRAP', async () => {
    const wrapper = mountForm({ type: 'AMRAP' })

    expect(wrapper.find('input[name="minutes"]').exists()).toBe(false)
    await wrapper.find('input[name="rounds"]').setValue('12')
    await wrapper.find('form').trigger('submit')

    expect(wrapper.emitted('submit')).toEqual([['12+0']])
  })

  it('asks only for rounds in an EMOM', async () => {
    const wrapper = mountForm({ type: 'EMOM' })

    expect(wrapper.findAll('input')).toHaveLength(2)
    await wrapper.find('input[name="rounds"]').setValue('10')
    await wrapper.find('form').trigger('submit')

    expect(wrapper.emitted('submit')).toEqual([['10']])
  })

  it('shows validation errors and does not submit', async () => {
    const wrapper = mountForm()

    await wrapper.find('input[name="seconds"]').setValue('75')
    await wrapper.find('form').trigger('submit')

    expect(wrapper.emitted('submit')).toBeUndefined()
    expect(wrapper.text()).toContain('Minutos es obligatorio')
    expect(wrapper.text()).toContain('Segundos debe ser un número entero entre 0 y 59')
    expect(wrapper.find('input[name="seconds"]').attributes('aria-invalid')).toBe('true')

    await wrapper.find('input[name="minutes"]').setValue('3')
    await wrapper.find('input[name="seconds"]').setValue('10')
    expect(wrapper.text()).not.toContain('obligatorio')
  })

  it('rejects a zero result', async () => {
    const wrapper = mountForm({ type: 'EMOM' })

    await wrapper.find('input[name="rounds"]').setValue('0')
    await wrapper.find('form').trigger('submit')

    expect(wrapper.find('[role="alert"]').text()).toBe('El resultado debe ser mayor que cero')
  })

  it('fills the form with the result being edited', async () => {
    const wrapper = mountForm({
      type: 'AMRAP',
      initialResult: '18+7 @ 60kg',
      submitLabel: 'Actualizar',
    })

    expect(wrapper.find('input[name="rounds"]').element.value).toBe('18')
    expect(wrapper.find('input[name="reps"]').element.value).toBe('7')
    expect(wrapper.find('input[name="weight"]').element.value).toBe('60')
    expect(wrapper.find('button[type="submit"]').text()).toBe('Actualizar')

    await wrapper.setProps({ type: 'EMOM', initialResult: '9' })
    expect(wrapper.find('input[name="rounds"]').element.value).toBe('9')
  })

  it('shows the error returned by the API and the busy state', () => {
    const wrapper = mountForm({
      serverErrors: { result: 'El resultado de un For Time debe ser un tiempo mm:ss' },
      submitting: true,
    })

    expect(wrapper.find('[role="alert"]').text()).toContain('mm:ss')
    expect(wrapper.find('button[type="submit"]').attributes('disabled')).toBeDefined()
    expect(wrapper.find('button[type="submit"]').text()).toBe('Guardando…')
  })

  it('emits cancel and can hide the cancel button', async () => {
    const wrapper = mountForm()
    await wrapper.find('button[type="button"]').trigger('click')
    expect(wrapper.emitted('cancel')).toHaveLength(1)

    expect(mountForm({ showCancel: false }).find('button[type="button"]').exists()).toBe(false)
  })
})
