import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw/http'
import { describe, expect, it } from 'vitest'
import type { CreateTokenRequest, TokenView, UserView } from '../../api/api'
import { renderApp } from '../../test/renderApp'
import { admin, server } from '../../test/server'

const agent: UserView = {
  id: 2,
  login: 'claude-code',
  name: 'Claude Code',
  type: 'AGENT',
  admin: false,
  active: true,
}
const SECRET = 'tsk_abcd1234_secret-part'

describe('API tokens', () => {
  it('shows a new secret only once and revokes a token', async () => {
    let tokens: TokenView[] = []
    const revoked: number[] = []
    server.use(
      http.get('/api/auth/me', () => HttpResponse.json(admin)),
      http.get('/api/projects', () => HttpResponse.json([])),
      http.get('/api/users', () => HttpResponse.json([admin, agent])),
      http.get('/api/users/2/tokens', () => HttpResponse.json(tokens)),
      http.post('/api/users/2/tokens', async ({ request }) => {
        const { name } = (await request.json()) as CreateTokenRequest
        const view: TokenView = {
          id: 7,
          name,
          prefix: 'tsk_abcd1234',
          createdAt: '2026-12-09T10:00:00Z',
          lastUsedAt: null,
          revoked: false,
        }
        tokens = [view]
        return HttpResponse.json({ token: SECRET, view }, { status: 201 })
      }),
      http.delete('/api/tokens/7', () => {
        revoked.push(7)
        tokens = tokens.map((t) => ({ ...t, revoked: true }))
        return new HttpResponse(null, { status: 204 })
      }),
    )
    const user = userEvent.setup()
    renderApp('/admin/users')

    await user.click(await screen.findByRole('button', { name: 'Tokens of claude-code' }))
    let dialog = screen.getByRole('dialog')
    for (const [client, setup] of [
      ['Claude Code', /claude mcp add/],
      ['Codex', /\[mcp_servers\.tsumiki\]/],
    ] as const) {
      expect(within(dialog).getByText(setup)).not.toBeVisible()
      await user.click(within(dialog).getByRole('button', { name: client }))
      expect(within(dialog).getByText(setup)).toBeVisible()
      expect(within(dialog).getByText(setup)).toHaveTextContent('Bearer tsk_...')
    }
    expect(within(dialog).getByText('No tokens yet.')).toBeInTheDocument()

    await user.type(within(dialog).getByLabelText('Token name'), 'laptop')
    await user.click(within(dialog).getByRole('button', { name: 'Create token' }))
    expect(await within(dialog).findByLabelText('New token')).toHaveValue(SECRET)
    expect(within(dialog).getByText('Copy the new token now')).toBeInTheDocument()
    expect(await within(dialog).findByRole('cell', { name: 'laptop' })).toBeInTheDocument()

    await user.click(within(dialog).getByRole('button', { name: 'Close' }))
    await user.click(screen.getByRole('button', { name: 'Tokens of claude-code' }))
    dialog = screen.getByRole('dialog')
    expect(await within(dialog).findByRole('cell', { name: 'laptop' })).toBeInTheDocument()
    expect(within(dialog).queryByLabelText('New token')).not.toBeInTheDocument()
    expect(dialog).not.toHaveTextContent(SECRET)

    await user.click(within(dialog).getByRole('button', { name: 'Revoke laptop' }))
    const confirm = screen.getByRole('dialog', { name: 'Revoke token "laptop"?' })
    await user.click(within(confirm).getByRole('button', { name: 'Revoke' }))
    expect(await within(dialog).findByText('Revoked')).toBeInTheDocument()
    expect(revoked).toEqual([7])
  })
})
