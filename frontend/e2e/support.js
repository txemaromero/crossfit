import { existsSync, readFileSync } from 'node:fs'
import { expect } from '@playwright/test'

/** KEY=value from the .env of the repository, without evaluating it (same rule as scripts/smoke-test.sh). */
function envValue(key) {
  const file = new URL('../../.env', import.meta.url)
  if (!existsSync(file)) return undefined
  return readFileSync(file, 'utf8')
    .split(/\r?\n/)
    .filter((line) => line.startsWith(`${key}=`))
    .at(-1)
    ?.slice(key.length + 1)
}

export const ADMIN = {
  email: process.env.ADMIN_EMAIL ?? envValue('ADMIN_EMAIL') ?? 'admin@crossfit.local',
  password: process.env.ADMIN_PASSWORD ?? envValue('ADMIN_PASSWORD') ?? 'Admin1234!',
}

/** Suffix that keeps the data of every run apart. */
export const stamp = () => `${Date.now()}${Math.floor(Math.random() * 1000)}`

/** Today in the time zone of the services (APP_TIMEZONE), as YYYY-MM-DD. */
export function today(timeZone = process.env.APP_TIMEZONE ?? 'Europe/Madrid') {
  return new Intl.DateTimeFormat('en-CA', { timeZone }).format(new Date())
}

/** Bearer token of a user, through the API (setup and clean-up, not what the tests check). */
export async function apiToken(request, { email, password }) {
  const response = await request.post('/api/auth/login', { data: { email, password } })
  expect(response.status(), `sign-in of ${email}`).toBe(200)
  return `Bearer ${(await response.json()).accessToken}`
}

/** Calls the API with a token and checks the status; returns the JSON body, if any. */
export async function api(request, token, method, path, { data, expected = 200 } = {}) {
  const response = await request.fetch(path, { method, data, headers: { Authorization: token } })
  expect(response.status(), `${method} ${path}`).toBe(expected)
  return response.status() === 204 ? null : response.json()
}

const MAILPIT_URL = (process.env.MAILPIT_URL ?? 'http://localhost:8025').replace(/\/$/, '')

/**
 * Path and query of the verification link in the last e-mail sent to `email`, read from Mailpit (the SMTP server
 * of the stack). The e-mail is sent right after the sign-up commits, so it is polled for a few seconds.
 */
export async function verificationLink(request, email) {
  let link = null
  await expect
    .poll(
      async () => {
        const list = await request.get(`${MAILPIT_URL}/api/v1/messages?limit=200`)
        if (!list.ok()) return null
        const message = (await list.json()).messages?.find((candidate) =>
          candidate.To?.some((to) => to.Address === email),
        )
        if (!message) return null
        const full = await (await request.get(`${MAILPIT_URL}/api/v1/message/${message.ID}`)).json()
        link = full.Text?.match(/\/verify-email\?token=[\w-]+/)?.[0] ?? null
        return link
      },
      { message: `verification e-mail for ${email} in Mailpit (${MAILPIT_URL})`, timeout: 15000 },
    )
    .not.toBeNull()
  return link
}

/** Signs in through the login form. */
export async function signIn(page, { email, password }) {
  await page.goto('/login')
  await page.getByLabel('Email').fill(email)
  await page.getByLabel('Contraseña').fill(password)
  await page.getByRole('button', { name: 'Iniciar sesión' }).click()
  await expect(page).toHaveURL(/\/$/)
}

/** The toast with `text` (several can be on screen at once); `type` narrows it: 'success', 'record'... */
export const toast = (page, text, type) =>
  page.locator(type ? `.toast--${type}` : '.toast', { hasText: text })
