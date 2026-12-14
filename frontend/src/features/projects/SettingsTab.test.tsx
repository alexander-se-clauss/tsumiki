import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw/http'
import { describe, expect, it } from 'vitest'
import type { ConnectionView, UserView } from '../../api/api'
import { formatDateTime } from '../../components/format'
import { renderApp } from '../../test/renderApp'
import { admin, server } from '../../test/server'
import { projectHandlers } from '../../test/tickets'

const agent: UserView = {
  id: 2,
  login: 'claude-code',
  name: 'Claude Code',
  type: 'AGENT',
  admin: false,
  active: true,
}
const bob: UserView = { ...agent, id: 3, login: 'bob', name: 'Bob', type: 'HUMAN' }

describe('project settings', () => {
  it('adds and removes members and shows why a removal fails', async () => {
    let members: UserView[] = [admin, { ...agent, active: false }]
    server.use(
      http.get('/api/projects/APP/members', () => HttpResponse.json(members)),
      ...projectHandlers(),
      http.get('/api/users', () => HttpResponse.json([admin, bob])),
      http.get('/api/projects/APP/github/repositories', () =>
        HttpResponse.json({ configured: true, repositories: [] }),
      ),
      http.put('/api/projects/APP/members/3', () => {
        members = [admin, bob, members[1]]
        return new HttpResponse(null, { status: 204 })
      }),
      http.delete('/api/projects/APP/members/2', () =>
        HttpResponse.json(
          {
            status: 409,
            title: 'Conflict',
            detail: 'The user still has assigned tickets in this project',
          },
          { status: 409 },
        ),
      ),
      http.delete('/api/projects/APP/members/3', () => {
        members = members.filter((m) => m.id !== 3)
        return new HttpResponse(null, { status: 204 })
      }),
    )
    const user = userEvent.setup()
    renderApp('/p/APP/settings')

    const list = await within(await screen.findByRole('main')).findByRole('list')
    expect(within(list).getAllByRole('listitem')).toHaveLength(2)
    expect(within(list).getByText('Deactivated')).toBeInTheDocument()

    await user.click(screen.getByRole('combobox', { name: 'Add member' }))
    expect(screen.queryByRole('option', { name: /Admin/ })).not.toBeInTheDocument()
    await user.click(screen.getByRole('option', { name: /Bob/ }))
    await user.click(screen.getByRole('button', { name: 'Add' }))
    expect(await within(list).findByText('bob')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Remove claude-code' }))
    expect(
      await screen.findByText('The user still has assigned tickets in this project'),
    ).toBeInTheDocument()
    expect(within(list).getByText('claude-code')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Remove bob' }))
    await waitFor(() => expect(within(list).queryByText('bob')).not.toBeInTheDocument())
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })
})

const REPOS = '/api/projects/APP/github/repositories'
const SECRET = 'github_pat_secret'

function connection(overrides: Partial<ConnectionView> = {}): ConnectionView {
  return {
    id: 1,
    repository: 'acme/app',
    state: 'CONNECTED',
    lastSuccessAt: '2026-12-08T10:00:00Z',
    nextAttemptAt: '2026-12-08T10:01:00Z',
    errorCode: null as unknown as ConnectionView['errorCode'],
    ...overrides,
  }
}

function validationError(field: string, message: string) {
  return HttpResponse.json(
    { status: 400, title: 'Bad Request', errors: { [field]: message } },
    { status: 400 },
  )
}

describe('GitHub repositories in project settings', () => {
  it('is hidden from members who are not admins', async () => {
    let listed = false
    server.use(
      http.get('/api/auth/me', () => HttpResponse.json({ ...admin, admin: false })),
      ...projectHandlers(),
      http.get('/api/users', () => HttpResponse.json([])),
      http.get(REPOS, () => {
        listed = true
        return HttpResponse.json({ configured: true, repositories: [] })
      }),
    )
    renderApp('/p/APP/settings')

    expect(await screen.findByRole('heading', { name: 'Members' })).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'GitHub repositories' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Connect repository' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Sync now' })).not.toBeInTheDocument()
    expect(listed).toBe(false)
  })

  it('requests a sync and shows it pending until the list reports it running', async () => {
    let repositories = [
      connection(),
      connection({ id: 2, repository: 'acme/old', state: 'DISCONNECTED', nextAttemptAt: null }),
    ]
    let accept = () => {}
    server.use(
      ...projectHandlers(),
      http.get('/api/users', () => HttpResponse.json([])),
      http.get(REPOS, () => HttpResponse.json({ configured: true, repositories })),
      http.post(`${REPOS}/1/sync`, async () => {
        await new Promise<void>((resolve) => (accept = resolve))
        repositories = [connection({ state: 'SYNCING' }), repositories[1]]
        return new HttpResponse(null, { status: 202 })
      }),
    )
    const user = userEvent.setup()
    renderApp('/p/APP/settings')

    const list = await screen.findByRole('list', { name: 'GitHub repositories' })
    const [connected, disconnected] = within(list).getAllByRole('listitem')
    expect(within(disconnected).getByRole('button', { name: 'Sync now' })).toBeDisabled()

    await user.click(within(connected).getByRole('button', { name: 'Sync now' }))
    await waitFor(() =>
      expect(within(connected).getByRole('button', { name: /Sync now/ })).toBeDisabled(),
    )
    accept()
    expect(await within(connected).findByText('Syncing')).toBeInTheDocument()
    expect(within(connected).getByRole('button', { name: 'Sync now' })).toBeDisabled()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('shows state, last success, error and next attempt of each repository', async () => {
    server.use(
      ...projectHandlers(),
      http.get('/api/users', () => HttpResponse.json([])),
      http.get(REPOS, () =>
        HttpResponse.json({
          configured: false,
          repositories: [
            connection(),
            connection({
              id: 2,
              repository: 'acme/api',
              state: 'ERROR',
              lastSuccessAt: null,
              nextAttemptAt: '2026-12-08T11:30:00Z',
              errorCode: 'CREDENTIALS',
            }),
          ],
        }),
      ),
    )
    renderApp('/p/APP/settings')

    const list = await screen.findByRole('list', { name: 'GitHub repositories' })
    const [ok, failing] = within(list).getAllByRole('listitem')
    expect(within(ok).getByText('acme/app')).toBeInTheDocument()
    expect(within(ok).getByText('Connected')).toBeInTheDocument()
    expect(within(failing).getByText('Error')).toBeInTheDocument()
    expect(within(failing).getByText(/Last success: never/)).toHaveTextContent(
      `Next attempt: ${formatDateTime('2026-12-08T11:30:00Z')}`,
    )
    expect(within(failing).getByText('GitHub rejected the token. Replace it.')).toBeInTheDocument()

    // Without the server key tokens cannot be stored, but disconnecting still works.
    expect(screen.getByText(/TSUMIKI_GITHUB_ENCRYPTION_KEY/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Connect repository' })).toBeDisabled()
    expect(within(ok).getByRole('button', { name: 'Replace token' })).toBeDisabled()
    expect(within(ok).getByRole('button', { name: 'Disconnect' })).toBeEnabled()
  })

  it('tests and connects a repository and replaces its token without showing it again', async () => {
    let repositories: ConnectionView[] = []
    const urls: string[] = []
    server.use(
      ...projectHandlers(),
      http.get('/api/users', () => HttpResponse.json([])),
      http.get(REPOS, () => HttpResponse.json({ configured: true, repositories })),
      http.post(`${REPOS}/test`, async ({ request }) => {
        urls.push(request.url)
        const body = (await request.json()) as { token: string }
        return body.token === SECRET
          ? HttpResponse.json({ repository: 'acme/app' })
          : validationError('token', 'was rejected by GitHub')
      }),
      http.post(REPOS, async ({ request }) => {
        urls.push(request.url)
        expect(request.headers.get('X-XSRF-TOKEN')).toBe('csrf')
        repositories = [connection({ state: 'IMPORTING', lastSuccessAt: null })]
        return HttpResponse.json(repositories[0], { status: 201 })
      }),
      http.put(`${REPOS}/1/token`, async ({ request }) => {
        urls.push(request.url)
        const body = (await request.json()) as { token: string }
        return body.token === 'new-secret'
          ? HttpResponse.json(repositories[0])
          : validationError('token', 'was rejected by GitHub')
      }),
    )
    document.cookie = 'XSRF-TOKEN=csrf'
    const user = userEvent.setup()
    renderApp('/p/APP/settings')

    await user.click(await screen.findByRole('button', { name: 'Connect repository' }))
    let dialog = screen.getByRole('dialog')
    await user.type(within(dialog).getByLabelText(/Repository/), 'acme/app')
    await user.type(within(dialog).getByLabelText(/Token/), 'wrong')
    await user.click(within(dialog).getByRole('button', { name: 'Test' }))
    expect(await within(dialog).findByText('was rejected by GitHub')).toBeInTheDocument()

    await user.clear(within(dialog).getByLabelText(/Token/))
    await user.type(within(dialog).getByLabelText(/Token/), SECRET)
    await user.click(within(dialog).getByRole('button', { name: 'Test' }))
    expect(await within(dialog).findByText('Access to acme/app verified.')).toBeInTheDocument()
    await user.click(within(dialog).getByRole('button', { name: 'Connect' }))

    const list = await screen.findByRole('list', { name: 'GitHub repositories' })
    expect(within(list).getByText('Importing')).toBeInTheDocument()
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()

    // A failed replacement keeps the dialog open; dismissing it clears the input.
    await user.click(within(list).getByRole('button', { name: 'Replace token' }))
    dialog = screen.getByRole('dialog')
    await user.type(within(dialog).getByLabelText(/New token/), 'bad')
    await user.click(within(dialog).getByRole('button', { name: 'Replace' }))
    expect(await within(dialog).findByText('was rejected by GitHub')).toBeInTheDocument()
    await user.click(within(dialog).getByRole('button', { name: 'Cancel' }))
    await user.click(within(list).getByRole('button', { name: 'Replace token' }))
    dialog = screen.getByRole('dialog')
    expect(within(dialog).getByLabelText(/New token/)).toHaveValue('')
    await user.type(within(dialog).getByLabelText(/New token/), 'new-secret')
    await user.click(within(dialog).getByRole('button', { name: 'Replace' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())

    await user.click(screen.getByRole('button', { name: 'Connect repository' }))
    expect(within(screen.getByRole('dialog')).getByLabelText(/Token/)).toHaveValue('')
    expect(document.body).not.toHaveTextContent(SECRET)
    expect(urls.some((url) => url.includes('secret'))).toBe(false)
  })

  it('disconnects after confirmation and reconnects with a new token', async () => {
    let repositories = [connection()]
    server.use(
      ...projectHandlers(),
      http.get('/api/users', () => HttpResponse.json([])),
      http.get(REPOS, () => HttpResponse.json({ configured: true, repositories })),
      http.delete(`${REPOS}/1`, () => {
        repositories = [connection({ state: 'DISCONNECTED', nextAttemptAt: null })]
        return new HttpResponse(null, { status: 204 })
      }),
      http.post(REPOS, async ({ request }) => {
        expect(await request.json()).toEqual({ repository: 'acme/app', token: SECRET })
        repositories = [connection({ state: 'IMPORTING' })]
        return HttpResponse.json(repositories[0])
      }),
    )
    const user = userEvent.setup()
    renderApp('/p/APP/settings')

    const list = await screen.findByRole('list', { name: 'GitHub repositories' })
    await user.click(within(list).getByRole('button', { name: 'Disconnect' }))
    const confirm = screen.getByRole('dialog', { name: 'Disconnect acme/app?' })
    expect(
      within(confirm).getByText(/Linked pull requests stay on the tickets/),
    ).toBeInTheDocument()
    await user.click(within(confirm).getByRole('button', { name: 'Disconnect' }))
    expect(await within(list).findByText('Disconnected')).toBeInTheDocument()

    await user.click(within(list).getByRole('button', { name: 'Reconnect' }))
    const dialog = screen.getByRole('dialog', { name: 'Reconnect acme/app' })
    expect(within(dialog).getByText(/imports all pull requests/)).toBeInTheDocument()
    expect(within(dialog).getByLabelText(/Repository/)).toHaveValue('acme/app')
    await user.type(within(dialog).getByLabelText(/Token/), SECRET)
    await user.click(within(dialog).getByRole('button', { name: 'Reconnect' }))
    expect(await within(list).findByText('Importing')).toBeInTheDocument()
  })
})
