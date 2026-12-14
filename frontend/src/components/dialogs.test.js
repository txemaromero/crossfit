import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import { useUiStore } from '@/stores/ui'
import AppToasts from './AppToasts.vue'
import ConfirmDialog from './ConfirmDialog.vue'
import ErrorState from './ErrorState.vue'
import ModalDialog from './ModalDialog.vue'
import Pagination from './Pagination.vue'
import StatusBadge from './StatusBadge.vue'

describe('ConfirmDialog', () => {
  it('is hidden while closed', () => {
    const wrapper = mount(ConfirmDialog, { props: { open: false, message: '¿Seguro?' } })

    expect(wrapper.find('[role="dialog"]').exists()).toBe(false)
  })

  it('asks for confirmation and emits the answer', async () => {
    const wrapper = mount(ConfirmDialog, {
      props: { open: true, title: 'Eliminar WOD', message: 'Se eliminará «Fran».' },
      attachTo: document.body,
    })

    expect(wrapper.find('[role="dialog"]').attributes('aria-modal')).toBe('true')
    expect(wrapper.text()).toContain('Se eliminará «Fran».')
    const [cancel, confirm] = wrapper.findAll('.modal__footer button')
    expect(confirm.classes()).toContain('btn-danger')
    await confirm.trigger('click')
    await cancel.trigger('click')

    expect(wrapper.emitted('confirm')).toHaveLength(1)
    expect(wrapper.emitted('cancel')).toHaveLength(1)
    wrapper.unmount()
  })

  it('cannot be closed while busy', async () => {
    const wrapper = mount(ConfirmDialog, { props: { open: true, message: 'x', busy: true } })

    expect(wrapper.find('.btn-danger').text()).toBe('Procesando…')
    await wrapper.find('.modal__close').trigger('click')
    expect(wrapper.emitted('cancel')).toBeUndefined()
  })
})

describe('ModalDialog', () => {
  it('closes with Escape and focuses the first field', async () => {
    const wrapper = mount(ModalDialog, {
      props: { open: false, title: 'Nuevo WOD' },
      slots: { default: '<input name="name" />' },
      attachTo: document.body,
    })

    await wrapper.setProps({ open: true })
    await new Promise((resolve) => setTimeout(resolve))
    expect(document.activeElement?.getAttribute('name')).toBe('name')

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))
    expect(wrapper.emitted('close')).toHaveLength(1)

    await wrapper.setProps({ open: false })
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))
    expect(wrapper.emitted('close')).toHaveLength(1)
    wrapper.unmount()
  })
})

describe('Pagination', () => {
  it('moves between pages', async () => {
    const wrapper = mount(Pagination, { props: { page: 0, totalPages: 3 } })

    expect(wrapper.text()).toContain('Página 1 de 3')
    const [previous, next] = wrapper.findAll('button')
    expect(previous.attributes('disabled')).toBeDefined()
    await next.trigger('click')
    expect(wrapper.emitted('update:page')).toEqual([[1]])
  })

  it('is hidden with a single page', () => {
    expect(
      mount(Pagination, { props: { page: 0, totalPages: 1 } })
        .find('nav')
        .exists(),
    ).toBe(false)
  })
})

describe('small components', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  it('shows errors with a retry button', async () => {
    const wrapper = mount(ErrorState, { props: { error: new Error('Sin conexión') } })

    expect(wrapper.text()).toContain('Sin conexión')
    await wrapper.find('button').trigger('click')
    expect(wrapper.emitted('retry')).toHaveLength(1)
    expect(mount(ErrorState, { props: { error: 'Texto' } }).text()).toContain('Texto')
  })

  it('translates proposal statuses', () => {
    expect(mount(StatusBadge, { props: { status: 'APPROVED' } }).text()).toBe('Aprobada')
  })

  it('lists and dismisses toasts', async () => {
    const ui = useUiStore()
    ui.notify('Guardado', 'success', 0)
    ui.notify('Algo falló', 'error', 0)
    const wrapper = mount(AppToasts)
    await wrapper.vm.$nextTick()

    expect(wrapper.findAll('.toast')).toHaveLength(2)
    expect(wrapper.find('.toast--error').attributes('role')).toBe('alert')
    await wrapper.find('.toast__close').trigger('click')
    expect(ui.toasts).toHaveLength(1)
  })
})
