import { fileURLToPath, URL } from 'node:url'
import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
import { serviceWorkerPlugin } from './build/serviceWorkerPlugin.js'

/**
 * Development proxy that mirrors the Nginx routing used in production:
 *  /api/internal/**                  → 404 (internal API, never reachable from the browser)
 *  /api/auth/**, /api/users/**,
 *  /api/admin/users[/**]             → user-service
 *  /api/** (everything else)         → wod-service
 * Keys are evaluated in insertion order; the first match wins.
 */
function apiProxy(userServiceUrl, wodServiceUrl) {
  const service = (target) => ({ target, changeOrigin: true })
  return {
    '^/api/internal(/|$)': { target: wodServiceUrl, bypass: () => false },
    '/api/auth/': service(userServiceUrl),
    '/api/users/': service(userServiceUrl),
    '^/api/admin/users(/|\\?|$)': service(userServiceUrl),
    '/api/': service(wodServiceUrl),
  }
}

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const proxy = apiProxy(
    env.USER_SERVICE_URL || 'http://localhost:8081',
    env.WOD_SERVICE_URL || 'http://localhost:8082',
  )

  return {
    plugins: [
      vue(),
      // /sw.js, only in the build: precaches the SPA so it opens (and the timer works) without a connection.
      serviceWorkerPlugin({
        template: fileURLToPath(new URL('./build/service-worker.js', import.meta.url)),
        publicDir: fileURLToPath(new URL('./public', import.meta.url)),
      }),
    ],
    resolve: {
      alias: {
        '@': fileURLToPath(new URL('./src', import.meta.url)),
      },
    },
    server: { port: 5173, strictPort: true, proxy },
    preview: { port: 4173, strictPort: true, proxy },
    build: {
      chunkSizeWarningLimit: 700,
    },
    test: {
      environment: 'jsdom',
      include: ['src/**/*.{test,spec}.js', 'build/**/*.test.js'],
      setupFiles: ['src/test/setup.js'],
      restoreMocks: true,
      coverage: {
        provider: 'v8',
        reporter: ['text-summary', 'lcov', 'html'],
        reportsDirectory: 'coverage',
        include: ['src/**/*.{js,vue}'],
        exclude: ['src/main.js', 'src/test/**', 'src/**/*.{test,spec}.js'],
      },
    },
  }
})
