import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw/http'
import { describe, expect, it } from 'vitest'
import type { UserView } from '../../api/api'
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
