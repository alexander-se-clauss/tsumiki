import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw/http'
import { describe, expect, it } from 'vitest'
import type { PageViewTicketSummary, SprintView, TicketSummary } from '../../api/api'
import { renderApp } from '../../test/renderApp'
import { admin, server } from '../../test/server'
import { agent, projectHandlers, ticket } from '../../test/tickets'

const active: SprintView = {
  id: 1,
  name: 'Sprint 1',
  goal: 'Ship login',
  startDate: '2026-12-01',
  endDate: '2026-12-14',
  state: 'ACTIVE',
}

// The first matching handler wins, so these come before the default (empty) sprint list.
function boardHandlers(sprints: SprintView[], items: TicketSummary[]) {
  return [
    http.get('/api/projects/APP/sprints', () => HttpResponse.json(sprints)),
    ...projectHandlers(),
    http.get('/api/projects/APP/tickets', () => {
      const page: PageViewTicketSummary = { items, page: 0, size: 200, total: items.length }
      return HttpResponse.json(page)
    }),
  ]
}

function lane(name: string) {
  return within(screen.getByRole('region', { name }))
}

describe('board tab', () => {
  it('is the default tab and points to the backlog without an active sprint', async () => {
    server.use(...boardHandlers([], []))
    const router = renderApp('/p/APP')

    expect(await screen.findByText('No active sprint')).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/p/APP/board')
    expect(screen.getByRole('link', { name: 'Start a sprint' })).toHaveAttribute(
      'href',
      '/p/APP/backlog',
    )
  })

  it('highlights progress and reveals sprint details on demand', async () => {
    server.use(...boardHandlers([active], [ticket({ status: 'DONE', sprintId: 1 })]))
    const user = userEvent.setup()
    renderApp('/p/APP/board')

    expect(await screen.findByText('1/1 done')).toBeVisible()
    expect(screen.queryByText('Ship login')).toBeNull()
    const details = screen.getByRole('button', { name: 'Sprint details' })
    await user.click(details)
    const dialog = screen.getByRole('dialog', { name: 'Sprint details' })
    expect(within(dialog).getByText('Ship login')).toBeVisible()
    expect(within(dialog).getByText(/1.* – .*14/)).toBeVisible()
    await user.keyboard('{Escape}')
    await waitFor(() => expect(dialog).not.toBeInTheDocument())
    expect(details).toHaveFocus()
  })

  it('shows the sprint in status lanes and filters the cards', async () => {
    server.use(
      ...boardHandlers(
        [active],
        [
          ticket({
            key: 'APP-1',
            title: 'Login form',
            pullRequestState: 'MERGED',
            status: 'IN_PROGRESS',
            sprintId: 1,
            checklist: { done: 2, total: 3 },
          }),
          ticket({ key: 'APP-2', title: 'Logout', status: 'REVIEW', sprintId: 1, assignee: agent }),
          ticket({
            key: 'APP-3',
            title: 'Session',
            status: 'REVIEW',
            sprintId: 1,
            assignee: admin,
          }),
        ],
      ),
    )
    const user = userEvent.setup()
    renderApp('/p/APP/board')

    expect(await screen.findByText('APP-1')).toBeInTheDocument()
    expect(screen.getByText(/0\/3 done/)).toBeInTheDocument()
    expect(lane('In progress').getByText('APP-1')).toBeInTheDocument()
    expect(lane('In progress').getByText('2/3')).toBeInTheDocument()
    expect(lane('In progress').getByRole('img', { name: 'Pull request: Merged' })).toBeVisible()
    expect(lane('Review').queryByRole('img', { name: /Pull request/ })).toBeNull()
    expect(lane('Review').getByRole('heading')).toHaveTextContent('Review · 2')

    await user.click(screen.getByLabelText('Only my tickets'))
    expect(screen.getByRole('combobox', { name: 'Assignee' })).toHaveTextContent('Me')
    expect(screen.queryByText('APP-2')).not.toBeInTheDocument()
    expect(screen.getByText('APP-3')).toBeInTheDocument()
    expect(screen.getByText('0/3 done')).toBeVisible()

    await user.click(screen.getByLabelText('Only my tickets'))
    await user.type(screen.getByRole('textbox', { name: 'Search' }), 'log')
    await waitFor(() => expect(screen.queryByText('APP-3')).not.toBeInTheDocument())
    expect(screen.getByText('APP-1')).toBeInTheDocument()
    expect(screen.getByText('APP-2')).toBeInTheDocument()
  })

  it('moves a card with the sprint, its lane status and the card above', async () => {
    const moves: unknown[] = []
    server.use(
      ...boardHandlers(
        [active],
        [
          ticket({ key: 'APP-1', status: 'REVIEW', sprintId: 1, sortOrder: 1000 }),
          ticket({ key: 'APP-2', status: 'REVIEW', sprintId: 1, sortOrder: 2000 }),
        ],
      ),
      http.post('/api/tickets/:key/move', async ({ request }) => {
        moves.push(await request.json())
        return HttpResponse.json(ticket())
      }),
    )
    renderApp('/p/APP/board')

    // Keyboard drag: lift APP-1, move it one card down, drop.
    const handle = (await screen.findByText('APP-1')).closest('[data-rfd-drag-handle-draggable-id]')
    fireEvent.keyDown(handle as Element, { key: ' ', code: 'Space', keyCode: 32 })
    fireEvent.keyDown(handle as Element, { key: 'ArrowDown', code: 'ArrowDown', keyCode: 40 })
    fireEvent.keyDown(handle as Element, { key: ' ', code: 'Space', keyCode: 32 })

    await waitFor(() =>
      expect(moves).toEqual([{ sprintId: 1, status: 'REVIEW', afterKey: 'APP-2' }]),
    )
  })
})
