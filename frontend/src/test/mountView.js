import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory } from 'vue-router'
import { createAppRouter } from '@/router'
import { SESSION_STORAGE_KEY } from '@/stores/auth'
import { tokenExpiringIn } from './jwt'

export const ATHLETE = {
  id: 5,
  name: 'Ana',
  email: 'ana@box.es',
  role: 'USER',
  weight: 60,
  height: 165,
}
export const ADMIN = {
  id: 1,
  name: 'Admin',
  email: 'admin@box.es',
  role: 'ADMIN',
  weight: null,
  height: null,
}

/**
 * Mounts a view with the real router (memory history) and a session of `user`. Charts are stubbed: jsdom has no
 * canvas.
 */
export async function mountView(
  component,
  { path = '/', props = {}, user = ATHLETE, stubs = {} } = {},
) {
  localStorage.clear()
  if (user) {
    localStorage.setItem(
      SESSION_STORAGE_KEY,
      JSON.stringify({ token: tokenExpiringIn(3600, { role: user.role }), user }),
    )
  }
  const pinia = createPinia()
  setActivePinia(pinia)
  const router = createAppRouter(createMemoryHistory())
  await router.push(path)
  await router.isReady()
  const wrapper = mount(component, {
    props,
    attachTo: document.body,
    global: {
      plugins: [pinia, router],
      stubs: { ProgressChart: true, ActivityChart: true, ...stubs },
    },
  })
  await flushPromises()
  return { wrapper, router }
}

/** Button whose text is exactly `text` (fails loudly when missing). */
export function buttonByText(wrapper, text) {
  const button = wrapper.findAll('button').find((candidate) => candidate.text() === text)
  if (!button) throw new Error(`No hay ningún botón «${text}»`)
  return button
}
