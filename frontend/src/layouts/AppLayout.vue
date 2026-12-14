<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useOnline } from '@/composables/useOnline'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'

const auth = useAuthStore()
const ui = useUiStore()
const route = useRoute()

const drawerOpen = ref(false)
const online = useOnline()

const userLinks = [
  { name: 'today', label: 'WOD del día' },
  { name: 'wods', label: 'WODs' },
  { name: 'benchmarks', label: 'Benchmarks' },
  { name: 'prs', label: 'Récords' },
  { name: 'stats', label: 'Estadísticas' },
  { name: 'history', label: 'Historial' },
  { name: 'propose', label: 'Proponer WOD' },
  { name: 'timer', label: 'Cronómetro' },
  { name: 'profile', label: 'Perfil' },
]

const adminLinks = [
  { name: 'admin-users', label: 'Usuarios' },
  { name: 'admin-wods', label: 'WODs' },
  { name: 'admin-benchmarks', label: 'Benchmarks' },
  { name: 'admin-proposals', label: 'Propuestas' },
]

const panelName = computed(() => (auth.isAdmin ? 'Panel administrador' : 'Panel usuario'))

watch(
  () => route.fullPath,
  () => {
    drawerOpen.value = false
  },
)

/** Ends the session; main.js takes the user to the login page. */
function logout() {
  auth.logout()
  ui.success('Has cerrado la sesión')
}
</script>

<template>
  <div class="app-layout" :class="{ 'app-layout--drawer-open': drawerOpen }">
    <header class="topbar">
      <button
        type="button"
        class="btn btn-ghost topbar__menu"
        aria-label="Abrir menú"
        aria-controls="app-sidebar"
        :aria-expanded="drawerOpen"
        @click="drawerOpen = true"
      >
        ☰
      </button>
      <span class="topbar__brand">crossfit</span>
    </header>

    <div v-if="drawerOpen" class="backdrop" aria-hidden="true" @click="drawerOpen = false"></div>

    <aside id="app-sidebar" class="sidebar" aria-label="Menú principal">
      <div class="sidebar__header">
        <div>
          <p class="sidebar__brand">crossfit</p>
          <p class="sidebar__panel">{{ panelName }}</p>
        </div>
        <button
          type="button"
          class="btn btn-ghost btn-sm sidebar__close"
          aria-label="Cerrar menú"
          @click="drawerOpen = false"
        >
          ✕
        </button>
      </div>

      <nav class="sidebar__nav">
        <RouterLink
          v-for="link in userLinks"
          :key="link.name"
          :to="{ name: link.name }"
          class="sidebar__link"
          active-class="is-active"
        >
          {{ link.label }}
        </RouterLink>

        <template v-if="auth.isAdmin">
          <p class="sidebar__section">Administración</p>
          <RouterLink
            v-for="link in adminLinks"
            :key="link.name"
            :to="{ name: link.name }"
            class="sidebar__link"
            active-class="is-active"
          >
            {{ link.label }}
          </RouterLink>
        </template>
      </nav>

      <div class="sidebar__footer">
        <p class="sidebar__user" :title="auth.user?.email">{{ auth.user?.name }}</p>
        <button type="button" class="btn btn-secondary btn-block" @click="logout">
          Cerrar sesión
        </button>
      </div>
    </aside>

    <main class="content">
      <div class="content__inner">
        <p v-if="!online" class="alert alert-warning offline-banner" role="status">
          Sin conexión. El cronómetro funciona; para consultar o guardar datos hace falta conexión.
        </p>
        <RouterView />
      </div>
    </main>
  </div>
</template>

<style scoped>
.topbar {
  position: sticky;
  top: 0;
  z-index: 20;
  display: flex;
  align-items: center;
  gap: var(--space-2);
  height: var(--topbar-height);
  padding: 0 var(--space-3);
  background: var(--color-surface);
  border-bottom: 1px solid var(--color-border);
}

.topbar__menu {
  font-size: var(--text-xl);
}

.topbar__brand {
  font-weight: 700;
}

.backdrop {
  position: fixed;
  inset: 0;
  z-index: 30;
  background: rgb(17 24 39 / 0.45);
}

.sidebar {
  position: fixed;
  inset: 0 auto 0 0;
  z-index: 40;
  display: flex;
  flex-direction: column;
  width: min(var(--sidebar-width), 85vw);
  background: var(--color-surface);
  border-right: 1px solid var(--color-border);
  transform: translateX(-100%);
  transition: transform 200ms ease;
}

.app-layout--drawer-open .sidebar {
  transform: translateX(0);
  box-shadow: var(--shadow-lg);
}

.sidebar__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  padding: var(--space-5);
  border-bottom: 1px solid var(--color-border);
}

.sidebar__brand {
  font-size: var(--text-lg);
  font-weight: 700;
}

.sidebar__panel {
  font-size: var(--text-sm);
  color: var(--color-text-muted);
}

.sidebar__nav {
  flex: 1;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: var(--space-3);
}

.sidebar__section {
  margin: var(--space-4) var(--space-3) var(--space-1);
  font-size: var(--text-xs);
  font-weight: 700;
  letter-spacing: 0.05em;
  text-transform: uppercase;
  color: var(--color-text-subtle);
}

.sidebar__link {
  display: block;
  padding: var(--space-2) var(--space-3);
  border-radius: var(--radius);
  color: var(--color-text);
  font-size: var(--text-sm);
  font-weight: 500;
  text-decoration: none;
}

.sidebar__link:hover {
  background: var(--color-surface-muted);
}

.sidebar__link.is-active {
  background: var(--color-primary);
  color: var(--color-on-primary);
}

.sidebar__footer {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  padding: var(--space-4) var(--space-5);
  border-top: 1px solid var(--color-border);
}

.sidebar__user {
  font-size: var(--text-sm);
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.content__inner {
  max-width: var(--content-max-width);
  margin: 0 auto;
  padding: var(--space-6) var(--space-4) var(--space-10);
}

.offline-banner {
  margin: 0 0 var(--space-4);
}

@media (min-width: 1024px) {
  .topbar,
  .backdrop,
  .sidebar__close {
    display: none;
  }

  .sidebar {
    transform: none;
    box-shadow: none;
    width: var(--sidebar-width);
  }

  .content {
    margin-left: var(--sidebar-width);
  }

  .content__inner {
    padding: var(--space-8);
  }
}

@media (prefers-reduced-motion: reduce) {
  .sidebar {
    transition: none;
  }
}
</style>
