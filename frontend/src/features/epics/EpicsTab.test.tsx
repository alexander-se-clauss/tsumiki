import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw/http'
import { describe, expect, it, vi } from 'vitest'
import type { CreateTicketCommand, TicketDetail } from '../../api/api'
import { renderApp } from '../../test/renderApp'
import { server } from '../../test/server'
import { projectHandlers, ticket } from '../../test/tickets'

vi.mock('../../components/MarkdownEditor', () => import('../../test/MarkdownEditorStub'))

describe('epics tab', () => {
  it('hints only for open epics with all tickets done', async () => {
    const epics = [
      ticket({ key: 'APP-1', type: 'EPIC', status: 'REVIEW', progress: { done: 3, total: 3 } }),
      ticket({ key: 'APP-2', type: 'EPIC', status: 'REVIEW', progress: { done: 2, total: 3 } }),
      ticket({ key: 'APP-3', type: 'EPIC', status: 'DONE', progress: { done: 3, total: 3 } }),
      ticket({ key: 'APP-4', type: 'EPIC', status: 'REVIEW', progress: { done: 0, total: 0 } }),
    ]
    server.use(
      http.get('/api/projects/APP/epics', () => HttpResponse.json(epics)),
      ...projectHandlers(),
    )
    renderApp('/p/APP/epics')

    const hint = await screen.findByText('All tickets done')
    expect(hint.closest('tr')).toHaveTextContent('APP-1')
  })

  it('shows the progress of each epic and creates an epic', async () => {
    const epics = [
      ticket({ key: 'APP-1', type: 'EPIC', title: 'Login', progress: { done: 2, total: 5 } }),
      ticket({ key: 'APP-2', type: 'EPIC', title: 'Billing', progress: { done: 0, total: 0 } }),
    ]
    const commands: CreateTicketCommand[] = []
    let created: TicketDetail | undefined
    server.use(
      http.get('/api/projects/APP/epics', () => HttpResponse.json(epics)),
      ...projectHandlers(),
      http.post('/api/projects/APP/tickets', async ({ request }) => {
        const command = (await request.json()) as CreateTicketCommand
        commands.push(command)
        created = ticket({ key: 'APP-3', ...command, assignee: null, epic: null })
        return HttpResponse.json(created, { status: 201 })
      }),
      http.get('/api/tickets/APP-3', () => HttpResponse.json(created)),
      http.get('/api/tickets/APP-3/comments', () => HttpResponse.json([])),
      http.get('/api/projects/APP/tickets', () =>
        HttpResponse.json({ items: [], page: 0, size: 200, total: 0 }),
      ),
    )
    const user = userEvent.setup()
    const router = renderApp('/p/APP/epics')

    const login = (await screen.findByText('Login')).closest('tr') as HTMLElement
    expect(within(login).getByText('2 of 5 done')).toBeInTheDocument()
    expect(within(login).getByRole('progressbar')).toHaveAttribute('aria-valuenow', '40')
    const billing = screen.getByText('Billing').closest('tr') as HTMLElement
    expect(within(billing).getByText('0 of 0 done')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Create epic' }))
    const dialog = screen.getByRole('dialog', { name: 'Create epic' })
    expect(within(dialog).getByRole('combobox', { name: 'Type' })).toHaveAttribute(
      'aria-disabled',
      'true',
    )
    await user.type(within(dialog).getByRole('textbox', { name: 'Title' }), 'Search')
    await user.click(within(dialog).getByRole('button', { name: 'Create' }))

    expect(await screen.findByRole('button', { name: 'Edit title' })).toHaveTextContent('Search')
    expect(router.state.location.pathname).toBe('/t/APP-3')
    expect(commands).toEqual([
      { type: 'EPIC', title: 'Search', description: '', priority: 'MEDIUM' },
    ])
  })
})
