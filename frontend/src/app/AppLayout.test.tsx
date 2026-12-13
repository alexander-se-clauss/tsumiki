import { act, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw/http'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { renderApp } from '../test/renderApp'
import { admin, server } from '../test/server'
import { projectHandlers, ticket } from '../test/tickets'

vi.mock('../features/admin/UsersPage', () => ({
  UsersPage: () => {
    throw new Error('Broken page')
  },
}))

function signedIn() {
  server.use(
    http.get('/api/auth/me', () => HttpResponse.json(admin)),
    http.get('/api/projects', () => HttpResponse.json([])),
  )
}

function setOnline(online: boolean) {
  vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(online)
  act(() => {
    window.dispatchEvent(new Event(online ? 'online' : 'offline'))
  })
}

describe('app shell', () => {
  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('shows a banner while the browser is offline', async () => {
    signedIn()
    renderApp('/')
    expect(await screen.findByText(/No projects yet/)).toBeInTheDocument()

    setOnline(false)
    expect(screen.getByText(/You are offline/)).toBeInTheDocument()

    setOnline(true)
    expect(screen.queryByText(/You are offline/)).not.toBeInTheDocument()
  })

  it('links to tickets waiting for me and updates the count after assigning a ticket to myself', async () => {
    let current = ticket({ status: 'REVIEW' })
    const statuses = ['DRAFT', 'ANALYSIS', 'IN_PROGRESS', 'REVIEW']
    server.use(
      ...projectHandlers(),
      http.get('/api/tickets/APP-1', () => HttpResponse.json(current)),
      http.get('/api/tickets/APP-1/comments', () => HttpResponse.json([])),
      http.patch('/api/tickets/APP-1', async ({ request }) => {
        expect(await request.json()).toMatchObject({ assigneeId: admin.id })
        current = { ...current, assignee: admin, version: current.version + 1 }
        return HttpResponse.json(current)
      }),
      http.get('/api/projects/APP/tickets', ({ request }) => {
        const params = new URL(request.url).searchParams
        expect(params.get('assignee')).toBe('me')
        expect(params.getAll('status')).toEqual(statuses)
        expect(params.get('size')).toBe('1')
        return HttpResponse.json({
          items: [ticket({ key: 'APP-2', assignee: admin, status: 'REVIEW' })],
          total: current.assignee ? 4 : 3,
          page: 0,
          size: 1,
        })
      }),
    )
    const user = userEvent.setup()
    renderApp('/t/APP-1')

    const link = await screen.findByRole('link', { name: 'Waiting for me (3)' })
    expect(within(link).getByText('3')).toBeVisible()
    expect(link).toHaveAttribute(
      'href',
      '/p/APP/tickets?assignee=me&status=DRAFT&status=ANALYSIS&status=IN_PROGRESS&status=REVIEW',
    )

    await user.click(await screen.findByRole('combobox', { name: 'Assignee' }))
    await user.click(await screen.findByRole('option', { name: /Admin$/ }))

    expect(await within(link).findByText('4')).toBeVisible()
    expect(screen.getByRole('link', { name: 'Waiting for me (4)' })).toBe(link)
  })

  it('opens the create dialog with c, but not while typing', async () => {
    server.use(
      ...projectHandlers(),
      http.get('/api/projects/APP/tickets', () =>
        HttpResponse.json({ items: [], page: 0, size: 50, total: 0 }),
      ),
    )
    const user = userEvent.setup()
    renderApp('/p/APP/tickets')
    const search = await screen.findByRole('textbox', { name: 'Search' })

    await user.type(search, 'c')
    expect(search).toHaveValue('c')
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()

    search.blur()
    await user.keyboard('c')
    expect(within(screen.getByRole('dialog')).getByText('Create ticket')).toBeInTheDocument()
  })

  it('catches a failing page and keeps the app bar', async () => {
    vi.spyOn(console, 'error').mockImplementation(() => {})
    signedIn()
    renderApp('/admin/users')

    expect(await screen.findByText('Broken page')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Reload' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Tsumiki' })).toBeInTheDocument()
    expect(document.title).toBe('Error · Tsumiki')
  })
})
