import { createRouter, createWebHistory } from 'vue-router'
import AppLayout from '@/layouts/AppLayout.vue'
import { useAuthStore } from '@/stores/auth'
import LoginView from '@/views/LoginView.vue'
import TodayView from '@/views/TodayView.vue'
import { pageTitle, resolveNavigation } from './guards'

/** Views other than the entry points are loaded on demand (Chart.js only travels with the chart views). */
export const routes = [
  {
    path: '/login',
    name: 'login',
    component: LoginView,
    meta: { guestOnly: true, title: 'Iniciar sesión' },
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('@/views/RegisterView.vue'),
    meta: { guestOnly: true, title: 'Registro' },
  },
  {
    // Link of the verification e-mail: open with or without a session.
    path: '/verify-email',
    name: 'verify-email',
    component: () => import('@/views/VerifyEmailView.vue'),
    meta: { title: 'Confirmar email' },
  },
  {
    path: '/',
    component: AppLayout,
    meta: { requiresAuth: true },
    children: [
      { path: '', name: 'today', component: TodayView, meta: { title: 'WOD del día' } },
      {
        path: 'wods',
        name: 'wods',
        component: () => import('@/views/WodsView.vue'),
        meta: { title: 'WODs' },
      },
      {
        path: 'wods/:id(\\d+)/result',
        name: 'wod-result',
        component: () => import('@/views/WodResultView.vue'),
        props: (route) => ({ id: Number(route.params.id) }),
        meta: { title: 'Introducir resultado' },
      },
      {
        path: 'history',
        name: 'history',
        component: () => import('@/views/HistoryView.vue'),
        meta: { title: 'Historial' },
      },
      {
        path: 'benchmarks',
        name: 'benchmarks',
        component: () => import('@/views/BenchmarksView.vue'),
        meta: { title: 'Benchmarks' },
      },
      {
        path: 'benchmarks/:id(\\d+)',
        name: 'benchmark-detail',
        component: () => import('@/views/BenchmarkDetailView.vue'),
        props: (route) => ({ id: Number(route.params.id) }),
        meta: { title: 'Benchmark' },
      },
      {
        path: 'prs',
        name: 'prs',
        component: () => import('@/views/PersonalRecordsView.vue'),
        meta: { title: 'Récords personales' },
      },
      {
        path: 'stats',
        name: 'stats',
        component: () => import('@/views/StatsView.vue'),
        meta: { title: 'Estadísticas' },
      },
      {
        path: 'propose',
        name: 'propose',
        component: () => import('@/views/ProposeView.vue'),
        meta: { title: 'Proponer WOD' },
      },
      {
        path: 'timer',
        name: 'timer',
        component: () => import('@/views/TimerView.vue'),
        meta: { title: 'Cronómetro' },
      },
      {
        path: 'profile',
        name: 'profile',
        component: () => import('@/views/ProfileView.vue'),
        meta: { title: 'Perfil' },
      },
      {
        path: 'admin',
        meta: { requiresAdmin: true },
        children: [
          { path: '', redirect: { name: 'admin-users' } },
          {
            path: 'users',
            name: 'admin-users',
            component: () => import('@/views/admin/AdminUsersView.vue'),
            meta: { title: 'Usuarios' },
          },
          {
            path: 'wods',
            name: 'admin-wods',
            component: () => import('@/views/admin/AdminWodsView.vue'),
            meta: { title: 'Gestión de WODs' },
          },
          {
            path: 'benchmarks',
            name: 'admin-benchmarks',
            component: () => import('@/views/admin/AdminBenchmarksView.vue'),
            meta: { title: 'Gestión de benchmarks' },
          },
          {
            path: 'proposals',
            name: 'admin-proposals',
            component: () => import('@/views/admin/AdminProposalsView.vue'),
            meta: { title: 'Propuestas' },
          },
        ],
      },
    ],
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('@/views/NotFoundView.vue'),
    meta: { title: 'Página no encontrada' },
  },
]

export function createAppRouter(history = createWebHistory()) {
  const router = createRouter({
    history,
    routes,
    scrollBehavior: (to, from, savedPosition) => savedPosition ?? { top: 0 },
  })
  router.beforeEach((to) => resolveNavigation(to, useAuthStore()))
  router.afterEach((to) => {
    document.title = pageTitle(to)
  })
  return router
}
