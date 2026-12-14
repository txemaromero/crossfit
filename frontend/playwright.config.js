import { defineConfig } from '@playwright/test'

/**
 * End-to-end tests of the SPA in Chrome against a running stack: BASE_URL is Nginx (http://localhost:8080, the e2e
 * job of ci.yml) or the Vite dev server with both services running (http://localhost:5173). They use the Chrome
 * installed on the machine, so no browser is downloaded.
 */
export default defineConfig({
  testDir: './e2e',
  // One at a time: the tests share the stack, and sign-in is rate limited per IP by Nginx.
  workers: 1,
  fullyParallel: false,
  forbidOnly: Boolean(process.env.CI),
  retries: 0,
  timeout: 60_000,
  expect: { timeout: 10_000 },
  reporter: process.env.CI
    ? [['list'], ['html', { open: 'never', outputFolder: 'playwright-report' }]]
    : 'list',
  use: {
    baseURL: process.env.BASE_URL ?? 'http://localhost:8080',
    channel: 'chrome',
    headless: true,
    locale: 'es-ES',
    timezoneId: 'Europe/Madrid',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },
})
