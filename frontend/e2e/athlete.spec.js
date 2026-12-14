import { expect, test } from '@playwright/test'
import { ADMIN, api, apiToken, signIn, stamp, toast, today, verificationLink } from './support.js'

/**
 * An athlete's day through the SPA: sign-up confirmed with the link of the e-mail (read from Mailpit), today's WOD
 * and its result, history, personal records with the
 * "¡Nuevo PR!" notice and the percentage calculator, a benchmark and a WOD proposal. The data is created with a
 * unique suffix and the athlete (with all their data) and the WOD are deleted at the end.
 */
test.describe('athlete', () => {
  const run = stamp()
  const athlete = {
    name: `Atleta E2E ${run}`,
    email: `e2e-${run}@example.com`,
    password: `E2e-${run}`,
  }
  const wodName = `WOD E2E ${run}`
  let adminToken
  let wodId
  let athleteId

  test.beforeAll(async ({ request }) => {
    adminToken = await apiToken(request, ADMIN)
    const wod = await api(request, adminToken, 'POST', '/api/wods', {
      expected: 201,
      data: {
        name: wodName,
        description: '21-15-9\nThrusters\nPull-ups',
        type: 'FOR_TIME',
        date: today(),
        approved: true,
      },
    })
    wodId = wod.id
  })

  test.afterAll(async ({ request }) => {
    if (athleteId) {
      await api(request, adminToken, 'DELETE', `/api/admin/users/${athleteId}`, { expected: 204 })
    }
    if (wodId) await api(request, adminToken, 'DELETE', `/api/wods/${wodId}`, { expected: 204 })
  })

  test('signs up, trains and follows their progress', async ({ page, request }) => {
    await test.step('creates an account, confirms the e-mail and enters the app', async () => {
      await page.goto('/register')
      await page.getByLabel('Nombre').fill(athlete.name)
      await page.getByLabel('Email').fill(athlete.email)
      await page.getByLabel('Contraseña', { exact: true }).fill(athlete.password)
      await page.getByLabel('Repite la contraseña').fill(athlete.password)
      await page.getByRole('button', { name: 'Crear cuenta' }).click()
      await expect(page.getByText(`Te hemos enviado un email a ${athlete.email}`)).toBeVisible()

      // Not before the link of the e-mail is opened.
      await page.getByRole('link', { name: 'Ir a iniciar sesión' }).click()
      await page.getByLabel('Email').fill(athlete.email)
      await page.getByLabel('Contraseña').fill(athlete.password)
      await page.getByRole('button', { name: 'Iniciar sesión' }).click()
      await expect(page.locator('.alert-warning')).toContainText('Confirma tu email')

      await page.goto(await verificationLink(request, athlete.email))
      await expect(page.getByText('Tu email está confirmado')).toBeVisible()
      await page.getByRole('link', { name: 'Iniciar sesión' }).click()
      await signIn(page, athlete)
      athleteId = await page.evaluate(
        () => JSON.parse(localStorage.getItem('wodtracker.session')).user.id,
      )
    })

    await test.step("logs a result for today's WOD", async () => {
      const card = page.locator('.wod-card', { hasText: wodName })
      await card.getByRole('link', { name: 'Añadir resultado' }).click()
      await expect(page.getByRole('heading', { name: 'Introducir resultado' })).toBeVisible()
      await page.locator('input[name="minutes"]').fill('4')
      await page.locator('input[name="seconds"]').fill('5')
      await page.getByRole('button', { name: 'Guardar resultado' }).click()

      await expect(toast(page, 'Resultado guardado')).toBeVisible()
      await page.goto('/')
      await expect(card).toContainText('04:05')
      await expect(card.getByRole('link', { name: 'Ver mi resultado' })).toBeVisible()
    })

    await test.step('finds it in the history', async () => {
      await page.goto('/history')
      await expect(page.locator('table')).toContainText(wodName)
      await expect(page.locator('table')).toContainText('04:05')
    })

    await test.step('logs lifts and gets the new PR notice', async () => {
      await page.goto('/prs')
      await page.locator('select[name="exercise"]').selectOption('BACK_SQUAT')
      await page.getByLabel('Peso (kg)').fill('100')
      await page.getByRole('button', { name: 'Registrar marca' }).click()
      await expect(toast(page, 'Primera marca en Sentadilla trasera: 100 kg')).toBeVisible()

      await page.getByLabel('Peso (kg)').fill('105')
      await page.getByRole('button', { name: 'Registrar marca' }).click()
      await expect(
        toast(page, '¡Nuevo PR en Sentadilla trasera! 105 kg (+5 kg)', 'record'),
      ).toBeVisible()
      await expect(page.locator('.best-list')).toContainText('105 kg')
    })

    await test.step('works out training loads from the 1RM', async () => {
      const calculator = page.locator('.calculator')
      await expect(calculator.locator('input[name="one-rep-max"]')).toHaveValue('105')
      // 75 % of 105 kg = 78,75 kg, rounded to 2,5 kg.
      await expect(calculator.getByRole('row', { name: '75 %' })).toContainText('80 kg')
      await calculator.locator('input[name="custom-percent"]').fill('72,5')
      await expect(calculator.locator('.custom-load')).toHaveText('El 72.5 % de 105 kg son 75 kg')
    })

    await test.step('beats their best mark in a benchmark', async () => {
      await page.goto('/benchmarks')
      await page.locator('.benchmark-card', { hasText: 'Fran' }).click()
      await expect(page.getByRole('heading', { name: 'Fran' })).toBeVisible()

      await page.locator('input[name="minutes"]').fill('5')
      await page.locator('input[name="seconds"]').fill('0')
      await page.getByRole('button', { name: 'Registrar resultado' }).click()
      await expect(toast(page, 'Primer resultado en Fran: 05:00')).toBeVisible()

      await page.locator('input[name="minutes"]').fill('4')
      await page.locator('input[name="seconds"]').fill('30')
      await page.getByRole('button', { name: 'Registrar resultado' }).click()
      await expect(toast(page, '¡Nuevo PR en Fran! 04:30 (antes, 05:00)', 'record')).toBeVisible()
    })

    await test.step('proposes a WOD', async () => {
      await page.goto('/propose')
      await page.getByLabel('Nombre').fill(`Propuesta E2E ${run}`)
      await page.locator('select[name="type"]').selectOption('AMRAP')
      await page.getByLabel('Descripción').fill('AMRAP 12 min: 10 burpees, 15 air squats')
      await page.getByRole('button', { name: 'Enviar propuesta' }).click()

      await expect(toast(page, 'Propuesta enviada')).toBeVisible()
      await expect(page.locator('main')).toContainText(`Propuesta E2E ${run}`)
      await expect(page.locator('main')).toContainText('Pendiente')
    })
  })
})
