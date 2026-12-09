import { expect, test } from '@playwright/test'

const adminLogin = process.env.TSUMIKI_ADMIN_LOGIN ?? 'admin'
const adminPassword = process.env.TSUMIKI_ADMIN_PASSWORD ?? 'change-me'

/** The main path through the app, against a running instance with an empty or used database. */
test('smoke: project, ticket, board, comment and agent token', async ({ page }) => {
  const suffix = Date.now().toString(36).toUpperCase().slice(-6)
  const projectKey = `E${suffix}`
  const agentLogin = `e2e-agent-${suffix.toLowerCase()}`
  const cspErrors: string[] = []
  page.on('console', (message) => {
    if (message.type() === 'error' && message.text().includes('Content Security Policy')) {
      cspErrors.push(message.text())
    }
  })

  await test.step('log in', async () => {
    await page.goto('/')
    await page.getByLabel('Login').fill(adminLogin)
    await page.getByLabel('Password').fill(adminPassword)
    await page.getByRole('button', { name: 'Sign in' }).click()
    await expect(page.getByRole('heading', { name: 'Projects' })).toBeVisible()
  })

  await test.step('create a project', async () => {
    await page.getByRole('button', { name: 'Create project' }).click()
    const dialog = page.getByRole('dialog')
    await dialog.getByLabel('Key').fill(projectKey)
    await dialog.getByLabel('Name').fill(`Smoke ${suffix}`)
    await dialog.getByRole('button', { name: 'Create' }).click()
    await expect(page.getByRole('button', { name: new RegExp(`Smoke ${suffix}`) })).toBeVisible()
  })

  await test.step('create and start a sprint', async () => {
    await page.getByRole('link', { name: 'Backlog' }).click()
    await page.getByRole('button', { name: 'Create sprint' }).click()
    await page.getByRole('dialog').getByRole('button', { name: 'Create' }).click()
    await page.getByRole('button', { name: 'Start sprint' }).click()
    await page.getByRole('dialog').getByRole('button', { name: 'Start sprint' }).click()
    await expect(page.getByRole('button', { name: 'Complete sprint' })).toBeVisible()
  })

  const ticketKey = `${projectKey}-1`
  await test.step('create a ticket and plan it into the sprint', async () => {
    await page.getByRole('button', { name: 'Create ticket' }).click()
    const dialog = page.getByRole('dialog')
    await dialog.getByLabel('Title').fill('Smoke ticket')
    await dialog.getByRole('button', { name: 'Create' }).click()
    await expect(page).toHaveURL(new RegExp(`/t/${ticketKey}$`))
    const sprint = page.getByRole('combobox', { name: 'Sprint' })
    await sprint.click()
    await page.getByRole('option', { name: /Sprint 1/ }).click()
    await expect(sprint).toContainText('Sprint 1')
  })

  await test.step('add a comment', async () => {
    const editor = page.locator('[contenteditable="true"]')
    await editor.click()
    await editor.pressSequentially('Smoke comment')
    await page.getByRole('button', { name: 'Comment', exact: true }).click()
    await expect(page.getByText('Smoke comment')).toBeVisible()
  })

  await test.step('drag the card on the board', async () => {
    await page.goto(`/p/${projectKey}/board`)
    const card = page.getByRole('button', { name: new RegExp(ticketKey) })
    const target = page.getByRole('region', { name: 'In progress' })
    await expect(card).toBeVisible()
    const from = await card.boundingBox()
    const to = await target.boundingBox()
    if (!from || !to) {
      throw new Error('Card or lane not visible')
    }
    await page.mouse.move(from.x + from.width / 2, from.y + from.height / 2)
    await page.mouse.down()
    await page.mouse.move(from.x + from.width / 2 + 10, from.y + from.height / 2, { steps: 5 })
    await page.mouse.move(to.x + to.width / 2, to.y + 80, { steps: 20 })
    await page.mouse.up()
    await expect(target.getByText(ticketKey)).toBeVisible()
    const response = await page.request.get(`/api/tickets/${ticketKey}`)
    expect((await response.json()).status).toBe('IN_PROGRESS')
  })

  const token = await test.step('create an agent with a token', async () => {
    await page.goto('/admin/users')
    await page.getByRole('button', { name: 'Create user' }).click()
    const dialog = page.getByRole('dialog')
    await dialog.getByRole('combobox', { name: 'Type' }).click()
    await page.getByRole('option', { name: 'Agent' }).click()
    await dialog.getByLabel('Login').fill(agentLogin)
    await dialog.getByLabel('Name').fill('E2E agent')
    await dialog.getByRole('button', { name: 'Create' }).click()
    await page.getByRole('button', { name: `Tokens of ${agentLogin}` }).click()
    const tokens = page.getByRole('dialog')
    await tokens.getByLabel('Token name').fill('smoke')
    await tokens.getByRole('button', { name: 'Create token' }).click()
    return tokens.getByLabel('New token').inputValue()
  })

  await test.step('call the API with the token', async () => {
    const response = await page.request.get('/api/auth/me', {
      headers: { Authorization: `Bearer ${token}` },
    })
    expect(response.ok()).toBe(true)
    expect((await response.json()).login).toBe(agentLogin)
  })

  expect(cspErrors).toEqual([])
})
