import { createPinia } from 'pinia'
import { createApp, watch } from 'vue'
import App from './App.vue'
import { configureClient } from './api/client'
import { registerServiceWorker } from './pwa/registerServiceWorker'
import { createAppRouter } from './router'
import { useAuthStore } from './stores/auth'
import './assets/styles/tokens.css'
import './assets/styles/base.css'

const app = createApp(App)
const pinia = createPinia()
app.use(pinia)

const auth = useAuthStore(pinia)
const router = createAppRouter()

configureClient({
  getToken: () => auth.token,
  onUnauthorized: () => auth.logout('expired'),
})

// When the session ends (logout, expiry or a 401), leave the private pages. After an expiry the login brings the
// user back to the page they were on.
watch(
  () => auth.isAuthenticated,
  (authenticated) => {
    const current = router.currentRoute.value
    if (!authenticated && current.matched.some((record) => record.meta.requiresAuth)) {
      const query = auth.endReason === 'expired' ? { redirect: current.fullPath } : {}
      router.replace({ name: 'login', query })
    }
  },
)

app.use(router)
app.mount('#app')

// Installable app that opens without a connection (the timer works in a box with no coverage).
registerServiceWorker()
