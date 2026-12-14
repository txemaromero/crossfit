/**
 * Navigation rules, as a pure function of the target route and the session:
 *  - meta.requiresAuth: anonymous users go to the login, remembering where they wanted to go,
 *  - meta.requiresAdmin: athletes go back to the WOD of the day,
 *  - meta.guestOnly (login, register): authenticated users go to the WOD of the day.
 *
 * @param {import('vue-router').RouteLocationNormalized} to
 * @param {{isAuthenticated: boolean, isAdmin: boolean}} session
 * @returns {true | import('vue-router').RouteLocationRaw}
 */
export function resolveNavigation(to, session) {
  const requires = (flag) => to.matched.some((record) => record.meta?.[flag])
  if (requires('requiresAuth') && !session.isAuthenticated) {
    return {
      name: 'login',
      query: to.fullPath && to.fullPath !== '/' ? { redirect: to.fullPath } : {},
    }
  }
  if (requires('requiresAdmin') && !session.isAdmin) {
    return { name: 'today' }
  }
  if (requires('guestOnly') && session.isAuthenticated) {
    return { name: 'today' }
  }
  return true
}

/** Only internal paths are accepted as redirect targets after logging in. */
export function safeRedirect(target) {
  return typeof target === 'string' && target.startsWith('/') && !target.startsWith('//')
    ? target
    : '/'
}

/** Browser tab title of a route. */
export function pageTitle(to) {
  const title = [...to.matched].reverse().find((record) => record.meta?.title)?.meta.title
  return title ? `${title} · crossfit` : 'crossfit'
}
