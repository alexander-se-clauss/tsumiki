import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw/http'
import { describe, expect, it, vi } from 'vitest'
import type { CreateTicketCommand, TicketDetail } from '../../api/api'
import { renderApp } from '../../test/renderApp'
import { server } from '../../test/server'
import { projectHandlers, ticket } from '../../test/tickets'

vi.mock('../../components/MarkdownEditor', () => import('../../test/MarkdownEditorStub'))

describe('create ticket dialog', () => {
  async function openDialog() {
    const commands: CreateTicketCommand[] = []
    let created: TicketDetail | undefined
    server.use(
      ...projectHandlers(),
      http.get('/api/projects/APP/tickets', () =>
        HttpResponse.json({ items: [], page: 0, size: 50, total: 0 }),
      ),
      http.post('/api/projects/APP/tickets', async ({ request }) => {
        const command = (await request.json()) as CreateTicketCommand
        commands.push(command)
        created = ticket({ key: 'APP-7', ...command, assignee: null, epic: null })
        return HttpResponse.json(created, { status: 201 })
      }),
      http.get('/api/tickets/APP-7', () => HttpResponse.json(created)),
      http.get('/api/tickets/APP-7/comments', () => HttpResponse.json([])),
    )
    const user = userEvent.setup()
    const router = renderApp('/p/APP/tickets')
    expect(await screen.findByText('No tickets match.')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Create ticket' }))
    const dialog = screen.getByRole('dialog')
    const description = () => within(dialog).getByRole('textbox', { name: 'Description' })
    async function selectType(name: string) {
      await user.click(within(dialog).getByRole('combobox', { name: 'Type' }))
      await user.click(screen.getByRole('option', { name }))
    }
    return { user, router, dialog, commands, description, selectType }
  }

  it('swaps untouched templates and submits an empty description', async () => {
    const { user, dialog, commands, description, selectType } = await openDialog()
    expect(description()).toHaveValue(
      '## Goal\n\n## Context\n\n## Tasks\n\n## Tests\n\n## Acceptance criteria\n\n## Out of scope',
    )
    await selectType('Bug')
    expect(description()).toHaveValue(
      '## Observed\n\n## Expected\n\n## Steps to reproduce\n\n## Context\n\n## Acceptance criteria',
    )
    await user.type(within(dialog).getByRole('textbox', { name: 'Title' }), 'Crash')
    await user.click(within(dialog).getByRole('button', { name: 'Create' }))
    await screen.findByRole('button', { name: 'Edit title' })
    expect(commands[0].description).toBe('')
  })

  it('keeps edits across type changes and opens the created ticket', async () => {
    const { user, router, dialog, commands, description, selectType } = await openDialog()
    await user.click(within(dialog).getByRole('button', { name: 'Create' }))
    expect(within(dialog).getByText('Title is required')).toBeInTheDocument()

    await user.clear(description())
    await user.type(description(), 'Steps to reproduce')
    await selectType('Bug')
    expect(description()).toHaveValue('Steps to reproduce')
    await user.type(within(dialog).getByRole('textbox', { name: 'Title' }), 'Crash on save')
    await user.click(within(dialog).getByRole('combobox', { name: 'Priority' }))
    await user.click(screen.getByRole('option', { name: 'High' }))
    await user.click(within(dialog).getByRole('button', { name: 'Create' }))

    expect(await screen.findByRole('button', { name: 'Edit title' })).toHaveTextContent(
      'Crash on save',
    )
    expect(router.state.location.pathname).toBe('/t/APP-7')
    expect(commands).toEqual([
      {
        type: 'BUG',
        title: 'Crash on save',
        description: 'Steps to reproduce',
        priority: 'HIGH',
      },
    ])
  })
})
