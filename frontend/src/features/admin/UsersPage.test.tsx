import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw/http'
import { describe, expect, it } from 'vitest'
import type { CreateUserCommand, UserView } from '../../api/api'
import { renderApp } from '../../test/renderApp'
import { admin, server } from '../../test/server'

describe('user administration', () => {
  it('creates an agent and a human', async () => {
    const users: UserView[] = [admin]
    const commands: CreateUserCommand[] = []
    server.use(
      http.get('/api/auth/me', () => HttpResponse.json(admin)),
      http.get('/api/projects', () => HttpResponse.json([])),
      http.get('/api/users', () => HttpResponse.json(users)),
      http.post('/api/users', async ({ request }) => {
        const command = (await request.json()) as CreateUserCommand
        commands.push(command)
        const created = { id: users.length + 1, admin: false, active: true, ...command }
        users.push(created)
        return HttpResponse.json(created, { status: 201 })
      }),
    )
    const user = userEvent.setup()
    renderApp('/admin/users')
    expect(await screen.findByRole('cell', { name: 'admin' })).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Create user' }))
    let dialog = screen.getByRole('dialog')
    await user.click(within(dialog).getByRole('combobox', { name: 'Type' }))
    await user.click(screen.getByRole('option', { name: 'Agent' }))
    expect(within(dialog).queryByLabelText(/Password/)).not.toBeInTheDocument()
    await user.type(within(dialog).getByLabelText(/Login/), 'claude-code')
    await user.type(within(dialog).getByLabelText(/Name/), 'Claude Code')
    await user.click(within(dialog).getByRole('button', { name: 'Create' }))
    const agentRow = (await screen.findByRole('cell', { name: 'claude-code' })).closest('tr')
    expect(within(agentRow as HTMLElement).getByText('Agent')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Create user' }))
    dialog = screen.getByRole('dialog')
    await user.type(within(dialog).getByLabelText(/Login/), 'bob')
    await user.type(within(dialog).getByLabelText(/Name/), 'Bob')
    await user.type(within(dialog).getByLabelText(/Password/), 'short')
    await user.click(within(dialog).getByRole('button', { name: 'Create' }))
    expect(within(dialog).getByText('At least 8 characters.')).toBeInTheDocument()
    await user.type(within(dialog).getByLabelText(/Password/), '-but-long-now')
    await user.click(within(dialog).getByRole('button', { name: 'Create' }))
    expect(await screen.findByRole('cell', { name: 'bob' })).toBeInTheDocument()

    expect(commands).toEqual([
      { type: 'AGENT', login: 'claude-code', name: 'Claude Code' },
      { type: 'HUMAN', login: 'bob', name: 'Bob', password: 'short-but-long-now' },
    ])
  })

  it('does not exist for users who are not admins', async () => {
    server.use(
      http.get('/api/auth/me', () => HttpResponse.json({ ...admin, admin: false })),
      http.get('/api/projects', () => HttpResponse.json([])),
    )
    const user = userEvent.setup()
    renderApp('/admin/users')

    expect(await screen.findByRole('heading', { name: 'Page not found' })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'User menu' }))
    expect(screen.queryByRole('menuitem', { name: 'Admin' })).not.toBeInTheDocument()
  })
})
