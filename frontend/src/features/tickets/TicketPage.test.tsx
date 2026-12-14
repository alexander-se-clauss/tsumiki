import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw/http'
import { describe, expect, it, vi } from 'vitest'
import type { CommentCommand, CommentView, TicketDetail, UpdateTicketCommand } from '../../api/api'
import { renderApp } from '../../test/renderApp'
import { admin, problem, server } from '../../test/server'
import { agent, projectHandlers, ticket } from '../../test/tickets'

vi.mock('../../components/MarkdownEditor', () => import('../../test/MarkdownEditorStub'))

/** Serves one ticket that PATCH updates (bumping its version), and records the PATCH bodies. */
function ticketHandlers(initial: TicketDetail, comments: CommentView[] = []) {
  let current = initial
  const patches: UpdateTicketCommand[] = []
  server.use(
    ...projectHandlers(),
    http.get('/api/tickets/APP-1', () => HttpResponse.json(current)),
    http.patch('/api/tickets/APP-1', async ({ request }) => {
      const command = (await request.json()) as UpdateTicketCommand
      patches.push(command)
      current = { ...current, ...command, version: current.version + 1 } as TicketDetail
      return HttpResponse.json(current)
    }),
    http.get('/api/tickets/APP-1/comments', () => HttpResponse.json(comments)),
  )
  return patches
}

function comment(overrides: Partial<CommentView>): CommentView {
  return {
    id: 1,
    ticketKey: 'APP-1',
    kind: 'USER',
    author: admin,
    body: 'Hello',
    createdAt: '2026-12-08T11:00:00Z',
    updatedAt: '2026-12-08T11:00:00Z',
    ...overrides,
  }
}

describe('ticket page', () => {
  it('shows linked pull requests and distinguishes disconnected checks', async () => {
    const pr = {
      repository: 'team/app',
      number: 7,
      url: 'https://github.com/team/app/pull/7',
      title: '<b>Login</b>',
      draft: true,
      headRef: 'APP-1',
      updatedAt: '2026-12-08T11:00:00Z',
    }
    ticketHandlers(
      ticket({
        pullRequests: [
          { ...pr, state: 'OPEN', checks: 'PENDING', disconnected: false },
          {
            ...pr,
            number: 2,
            url: 'https://github.com/team/app/pull/2',
            title: 'Earlier attempt',
            state: 'CLOSED',
            checks: 'SUCCESS',
            disconnected: true,
          },
        ],
      }),
    )
    renderApp('/t/APP-1')

    const link = await screen.findByRole('link', { name: 'team/app#7' })
    expect(link).toHaveAttribute('href', pr.url)
    expect(link).toHaveAttribute('target', '_blank')
    expect(link).toHaveAttribute('rel', 'noopener noreferrer')
    expect(screen.getByText(pr.title)).toBeVisible()
    expect(screen.getByText('Open · Draft · CI: Pending')).toBeVisible()
    expect(screen.getByText('Closed · Disconnected · Last CI: Success')).toBeVisible()
  })

  it('marks an epic done from the completion alert', async () => {
    const patches = ticketHandlers(
      ticket({ type: 'EPIC', status: 'REVIEW', progress: { done: 1, total: 1 } }),
    )
    const child = ticket({ key: 'APP-2', status: 'DONE' })
    server.use(
      http.get('/api/projects/APP/tickets', () =>
        HttpResponse.json({ items: [child], page: 0, size: 200, total: 1 }),
      ),
    )
    const user = userEvent.setup()
    renderApp('/t/APP-1')

    const message = await screen.findByText('All tickets of this epic are done.')
    await user.click(screen.getByRole('button', { name: 'Mark epic done' }))

    await waitFor(() => expect(message).not.toBeInTheDocument())
    expect(patches).toEqual([{ status: 'DONE', version: 3 }])
  })

  it('edits the description with the current version', async () => {
    const patches = ticketHandlers(ticket())
    const user = userEvent.setup()
    renderApp('/t/APP-1')

    expect(await screen.findByText('Old text')).toBeInTheDocument()
    expect(screen.queryByText('Pull requests')).toBeNull()
    await user.click(screen.getByRole('button', { name: 'Edit' }))
    const editor = screen.getByRole('textbox', { name: 'Markdown editor' })
    await user.clear(editor)
    await user.type(editor, 'New **text**')
    await user.click(screen.getByRole('button', { name: 'Save' }))

    expect(await screen.findByText('text', { selector: 'strong' })).toBeInTheDocument()
    expect(screen.queryByRole('textbox', { name: 'Markdown editor' })).not.toBeInTheDocument()
    expect(patches).toEqual([{ description: 'New **text**', version: 3 }])
  })

  it('changes the status with the version and shows a conflict instead of overwriting', async () => {
    const patches = ticketHandlers(ticket())
    const user = userEvent.setup()
    renderApp('/t/APP-1')

    await user.click(await screen.findByRole('combobox', { name: 'Status' }))
    await user.click(screen.getByRole('option', { name: 'Review' }))
    await waitFor(() => expect(patches).toEqual([{ status: 'REVIEW', version: 3 }]))

    server.use(http.patch('/api/tickets/APP-1', () => problem(409, 'Conflict'), { once: true }))
    await user.click(screen.getByRole('combobox', { name: 'Priority' }))
    await user.click(screen.getByRole('option', { name: /Urgent/ }))

    expect(await screen.findByText(/This ticket was changed by someone else/)).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Reload' }))
    expect(screen.queryByText(/This ticket was changed by someone else/)).not.toBeInTheDocument()
    expect(patches).toHaveLength(1)
  })

  it('adds, edits and deletes comments', async () => {
    const comments = [
      comment({ id: 1, kind: 'SYSTEM', author: agent, body: 'Status: BACKLOG → ANALYSIS' }),
      comment({ id: 2, author: agent, body: 'Agent findings' }),
    ]
    ticketHandlers(ticket(), comments)
    server.use(
      http.post('/api/tickets/APP-1/comments', async ({ request }) => {
        const { body } = (await request.json()) as CommentCommand
        const created = comment({ id: 3, body })
        comments.push(created)
        return HttpResponse.json(created, { status: 201 })
      }),
      http.patch('/api/comments/3', async ({ request }) => {
        const { body } = (await request.json()) as CommentCommand
        comments[2] = { ...comments[2], body, updatedAt: '2026-12-08T12:00:00Z' }
        return HttpResponse.json(comments[2])
      }),
      http.delete('/api/comments/3', () => {
        comments.pop()
        return new HttpResponse(null, { status: 204 })
      }),
    )
    const user = userEvent.setup()
    renderApp('/t/APP-1')

    expect(await screen.findByText(/Status: Backlog → Analysis/)).toBeInTheDocument()
    expect(screen.getByText('Agent findings')).toBeInTheDocument()
    // Admins may delete any user comment, but only edit their own.
    expect(screen.queryByRole('button', { name: 'Edit comment' })).not.toBeInTheDocument()
    expect(screen.getAllByRole('button', { name: 'Delete comment' })).toHaveLength(1)

    await user.type(screen.getByRole('textbox', { name: 'Add a comment' }), 'Looks *good*')
    await user.click(screen.getByRole('button', { name: 'Comment' }))
    expect(await screen.findByText('good', { selector: 'em' })).toBeInTheDocument()
    expect(screen.getByRole('textbox', { name: 'Add a comment' })).toHaveValue('')

    await user.click(screen.getByRole('button', { name: 'Edit comment' }))
    const editor = screen.getByRole('textbox', { name: 'Markdown editor' })
    await user.clear(editor)
    await user.type(editor, 'Looks great')
    await user.click(screen.getByRole('button', { name: 'Save' }))
    expect(await screen.findByText('Looks great')).toBeInTheDocument()
    expect(screen.getByText(/\(edited\)/)).toBeInTheDocument()

    const own = screen.getAllByRole('button', { name: 'Delete comment' })[1]
    await user.click(own)
    // The confirm button has the focus: Enter confirms.
    expect(within(screen.getByRole('dialog')).getByRole('button', { name: 'Delete' })).toHaveFocus()
    await user.keyboard('{Enter}')
    await waitFor(() => expect(screen.queryByText('Looks great')).not.toBeInTheDocument())
  })

  it('copies key and title for a commit message', async () => {
    ticketHandlers(ticket())
    const user = userEvent.setup()
    const writeText = vi.spyOn(navigator.clipboard, 'writeText')
    renderApp('/t/APP-1')

    await user.click(await screen.findByRole('button', { name: 'Copy key and title' }))

    expect(writeText).toHaveBeenCalledWith('APP-1 Fix login')
    expect(await screen.findByRole('tooltip', { name: 'Copied' })).toBeInTheDocument()
  })

  it('says when copying is not possible', async () => {
    ticketHandlers(ticket())
    const user = userEvent.setup()
    vi.spyOn(navigator.clipboard, 'writeText').mockRejectedValue(new Error('not allowed'))
    renderApp('/t/APP-1')

    await user.click(await screen.findByRole('button', { name: 'Copy key and title' }))

    expect(await screen.findByRole('tooltip', { name: 'Copying needs HTTPS' })).toBeInTheDocument()
  })
})
