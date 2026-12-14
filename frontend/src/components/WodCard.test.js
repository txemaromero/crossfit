import { mount, RouterLinkStub } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import WodCard from './WodCard.vue'

const FRAN = {
  id: 7,
  name: 'Fran',
  description: '21-15-9\nThrusters (43/29 kg)\nPull-ups',
  type: 'FOR_TIME',
  date: '2026-03-21',
  approved: true,
  myResult: null,
}

function mountCard(props) {
  return mount(WodCard, {
    props: { wod: FRAN, today: '2026-03-21', ...props },
    global: { stubs: { RouterLink: RouterLinkStub } },
  })
}

describe('WodCard', () => {
  it('shows name, type badge and description with line breaks', () => {
    const wrapper = mountCard()

    expect(wrapper.find('h2').text()).toBe('Fran')
    expect(wrapper.find('.type-badge').text()).toBe('For Time')
    expect(wrapper.find('.pre-line').text()).toContain('Thrusters (43/29 kg)')
    expect(wrapper.find('.pre-line').element.textContent).toContain('\n')
  })

  it('invites to add the result when there is none', () => {
    const link = mountCard().findComponent(RouterLinkStub)

    expect(link.text()).toBe('Añadir resultado')
    expect(link.props('to')).toEqual({ name: 'wod-result', params: { id: 7 } })
    expect(link.classes()).toContain('btn-primary')
  })

  it('shows the registered result', () => {
    const wrapper = mountCard({ wod: { ...FRAN, myResult: { id: 3, result: '04:05 @ 40kg' } } })

    expect(wrapper.text()).toContain('Tu resultado: 04:05 @ 40kg')
    expect(wrapper.findComponent(RouterLinkStub).text()).toBe('Ver mi resultado')
  })

  it('does not allow results for future WODs', () => {
    const wrapper = mountCard({ wod: { ...FRAN, date: '2026-03-22' } })

    expect(wrapper.findComponent(RouterLinkStub).exists()).toBe(false)
    expect(wrapper.text()).toContain('el día del WOD')
  })

  it('shows the date, the draft badge and can hide the action', () => {
    const wrapper = mountCard({
      wod: { ...FRAN, approved: false },
      showDate: true,
      hideAction: true,
    })

    expect(wrapper.text()).toContain('21 de marzo de 2026')
    expect(wrapper.text()).toContain('Borrador')
    expect(wrapper.find('footer').exists()).toBe(false)
  })
})
