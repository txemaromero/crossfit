import { expect, test } from '@playwright/test'
import { ADMIN, api, apiToken, signIn, stamp, toast, today } from './support.js'

/**
 * The administrator through the SPA: signs in, approves the proposal of an athlete it created (which becomes today's WOD), creates
 * a WOD and removes the athlete together with their data, which also goes through the internal call from
 * user-service to wod-service. Whatever the test leaves behind is deleted at the end.
 */
test.describe('administrator', () => {
  const run = stamp()
  const athlete = {
    name: `Atleta Propuestas ${run}`,
    email: `e2e-admin-${run}@example.com`,
    password: `E2e-${run}`,
  }
  const proposalName = `Propuesta E2E ${run}`
  const wodName = `WOD admin E2E ${run}`
  let adminToken
  let athleteId

  test.beforeAll(async ({ request }) => {
    adminToken = await apiToken(request, ADMIN)
    // Created by the administrator, so it needs no e-mail verification.
    const created = await api(request, adminToken, 'POST', '/api/admin/users', {
      expected: 201,
      data: { ...athlete, role: 'USER' },
    })
    athleteId = created.id
    const athleteToken = await apiToken(request, athlete)
    await api(request, athleteToken, 'POST', '/api/proposals', {
      expected: 201,
      data: { name: proposalName, description: 'EMOM 10 min: 5 power cleans', type: 'EMOM' },
    })
  })

  test.afterAll(async ({ request }) => {
    const day = today()
    const wods = await api(request, adminToken, 'GET', `/api/wods?from=${day}&to=${day}&size=100`)
    for (const wod of wods.content.filter((w) => [proposalName, wodName].includes(w.name))) {
      await api(request, adminToken, 'DELETE', `/api/wods/${wod.id}`, { expected: 204 })
    }
    // Only when the test stopped before removing the athlete.
    const left = await request.fetch(`/api/admin/users/${athleteId}`, {
      headers: { Authorization: adminToken },
    })
    if (left.status() === 200) {
      await api(request, adminToken, 'DELETE', `/api/admin/users/${athleteId}`, { expected: 204 })
    }
  })

  test('manages proposals, WODs and users', async ({ page }) => {
    await test.step('signs in and sees the administration section', async () => {
      await signIn(page, ADMIN)
      await expect(page.getByRole('navigation')).toContainText('Administración')
    })

    await test.step('approves the proposal, which is scheduled for today', async () => {
      await page.goto('/admin/proposals')
      const proposal = page.locator('.proposal-list .card', { hasText: proposalName })
      await expect(proposal).toContainText(`Propuesta por ${athlete.name}`)
      await proposal.getByRole('button', { name: 'Aprobar' }).click()

      const dialog = page.getByRole('dialog', { name: `Aprobar «${proposalName}»` })
      await expect(dialog.getByLabel('Fecha del WOD')).toHaveValue(today())
      await page.getByRole('button', { name: 'Aprobar y programar' }).click()
      await expect(toast(page, `Propuesta aprobada: WOD «${proposalName}»`)).toBeVisible()
      await expect(proposal).toHaveCount(0)
    })

    await test.step('creates a WOD', async () => {
      await page.goto('/admin/wods')
      await page.getByRole('button', { name: 'Nuevo WOD' }).click()
      const dialog = page.getByRole('dialog', { name: 'Nuevo WOD' })
      await dialog.getByLabel('Nombre').fill(wodName)
      await dialog.locator('select[name="type"]').selectOption('AMRAP')
      await dialog.getByLabel('Fecha').fill(today())
      await dialog
        .getByLabel('Descripción')
        .fill('AMRAP 15 min: 5 pull-ups, 10 push-ups, 15 squats')
      await dialog.getByLabel('Publicado').check()
      await page.getByRole('button', { name: 'Crear WOD' }).click()

      await expect(toast(page, 'WOD creado')).toBeVisible()
      await expect(page.locator('table')).toContainText(wodName)
      await expect(page.locator('table')).toContainText(proposalName)
    })

    await test.step('removes the athlete with all their data', async () => {
      await page.goto('/admin/users')
      await page.getByLabel('Buscar').fill(athlete.email)
      const row = page.getByRole('row', { name: new RegExp(athlete.name) })
      await row.getByRole('button', { name: 'Eliminar' }).click()

      const dialog = page.getByRole('dialog', { name: 'Eliminar usuario' })
      await dialog.getByRole('button', { name: 'Eliminar' }).click()
      await expect(toast(page, `${athlete.name} y todos sus datos se han eliminado`)).toBeVisible()
      await expect(page.getByRole('row', { name: new RegExp(athlete.name) })).toHaveCount(0)
    })
  })
})
