import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { delay } from 'msw'
import { http, HttpResponse } from 'msw/http'
import { describe, expect, it } from 'vitest'
import type { PageViewTicketSummary, SprintView, TicketSummary } from '../../api/api'
import { renderApp } from '../../test/renderApp'
import { problem, server } from '../../test/server'
import { projectHandlers, ticket } from '../../test/tickets'

const active: SprintView = {
  id: 1,
  name: 'Sprint 1',
  goal: 'Ship login',
  startDate: '2026-12-01',
  endDate: '2026-12-14',
  state: 'ACTIVE',
}
const planned: SprintView = {
  id: 2,
  name: 'Sprint 2',
  goal: '',
  startDate: null,
  endDate: null,
  state: 'PLANNED',
}

/** Sprints and the tickets of each section (`backlog` or the sprint id). */
// The first matching handler wins, so these come before the default (empty) sprint list.
function backlogHandlers(sprints: SprintView[], sections: Record<string, TicketSummary[]>) {
  return [
    http.get('/api/projects/APP/sprints', () => HttpResponse.json(sprints)),
    ...projectHandlers(),
    http.get('/api/projects/APP/tickets', ({ request }) => {
      const items = sections[new URL(request.url).searchParams.get('sprint') ?? ''] ?? []
      const page: PageViewTicketSummary = { items, page: 0, size: 200, total: items.length }
      return HttpResponse.json(page)
    }),
  ]
}

function section(name: string) {
  const heading = screen.getByRole('heading', { name: new RegExp(`^${name}`) })
  return within(heading.closest('.MuiPaper-root') as HTMLElement)
}

describe('backlog tab', () => {
  it('shows the 409 when another sprint is already active', async () => {
    server.use(
      ...backlogHandlers([active, planned], {}),
      http.post('/api/sprints/2/start', () => problem(409, 'Another sprint is active')),
    )
    const user = userEvent.setup()
    renderApp('/p/APP/backlog')

    await user.click(await screen.findByRole('button', { name: 'Start sprint' }))
    await user.click(
      within(screen.getByRole('dialog')).getByRole('button', { name: 'Start sprint' }),
    )

    expect(await screen.findByText('Another sprint is active')).toBeInTheDocument()
    expect(screen.getByRole('dialog')).toBeInTheDocument()
  })

  it('completes the active sprint and moves the open tickets where the user chooses', async () => {
    const bodies: unknown[] = []
    server.use(
      ...backlogHandlers([active, planned], {
        '1': [
          ticket({ key: 'APP-1', sprintId: 1 }),
          ticket({ key: 'APP-2', sprintId: 1, status: 'IN_PROGRESS' }),
          ticket({ key: 'APP-3', sprintId: 1, status: 'DONE' }),
        ],
      }),
      http.post('/api/sprints/1/complete', async ({ request }) => {
        bodies.push(await request.json())
        return HttpResponse.json({ ...active, state: 'CLOSED' })
      }),
    )
    const user = userEvent.setup()
    renderApp('/p/APP/backlog')

    expect(await screen.findByText('Ship login')).toBeInTheDocument()
    expect(screen.queryByText('APP-3')).not.toBeInTheDocument()
    await user.click(await screen.findByRole('button', { name: 'Complete sprint' }))
    const dialog = within(screen.getByRole('dialog'))
    expect(dialog.getByText(/2 tickets are not done/)).toBeInTheDocument()
    expect(dialog.getByRole('combobox', { name: 'Move open tickets to' })).toHaveTextContent(
      'Sprint 2',
    )

    await user.click(dialog.getByRole('combobox', { name: 'Move open tickets to' }))
    await user.click(screen.getByRole('option', { name: 'Backlog' }))
    await user.click(dialog.getByRole('button', { name: 'Complete sprint' }))

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(bodies).toEqual([{ moveOpenTo: 'BACKLOG' }])
  })

  it('reorders optimistically and rolls back when the move fails', async () => {
    const moves: unknown[] = []
    let failMove: () => void = () => undefined
    server.use(
      // Once the move is sent, the refetch never answers: the order shown is the cache's own.
      http.get('/api/projects/APP/tickets', async () => {
        if (moves.length > 0) {
          await delay('infinite')
        }
      }),
      ...backlogHandlers([], { backlog: [ticket({ key: 'APP-1' }), ticket({ key: 'APP-2' })] }),
      http.post('/api/tickets/:key/move', async ({ request }) => {
        moves.push(await request.json())
        await new Promise<void>((resolve) => (failMove = resolve))
        return problem(400, 'Bad move')
      }),
    )
    renderApp('/p/APP/backlog')
    const order = () =>
      section('Backlog')
        .getAllByText(/^APP-\d$/)
        .map((el) => el.textContent)

    expect(await screen.findByText('APP-1')).toBeInTheDocument()
    // Keyboard drag: lift APP-1, move it one row down, drop.
    const handle = screen.getByText('APP-1').closest('[data-rfd-drag-handle-draggable-id]')
    fireEvent.keyDown(handle as Element, { key: ' ', code: 'Space', keyCode: 32 })
    fireEvent.keyDown(handle as Element, { key: 'ArrowDown', code: 'ArrowDown', keyCode: 40 })
    fireEvent.keyDown(handle as Element, { key: ' ', code: 'Space', keyCode: 32 })

    await waitFor(() => expect(moves).toEqual([{ sprintId: null, afterKey: 'APP-2' }]))
    expect(order()).toEqual(['APP-2', 'APP-1'])

    failMove()
    expect(await screen.findByText('The ticket could not be moved.')).toBeInTheDocument()
    expect(screen.getByText('Bad move')).toBeInTheDocument()
    expect(order()).toEqual(['APP-1', 'APP-2'])
  })
})
