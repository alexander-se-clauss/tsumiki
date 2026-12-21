import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw/http'
import { expect, it } from 'vitest'
import { renderApp } from '../../test/renderApp'
import { admin, server } from '../../test/server'

const createdAt = '2026-12-09T10:00:00Z'

it('shows the active sprint of each project and filters by key or name', async () => {
  server.use(
    http.get('/api/auth/me', () => HttpResponse.json(admin)),
    http.get('/api/projects', () =>
      HttpResponse.json([
        { key: 'APP', name: 'Mobile client', description: '', createdAt },
        { key: 'WEB', name: 'Shop', description: '', createdAt },
      ]),
    ),
    http.get('/api/projects/:key/sprints', ({ params, request }) => {
      const active = new URL(request.url).searchParams.get('state') === 'ACTIVE'
      return HttpResponse.json(
        active && params.key === 'APP'
          ? [{ id: 1, name: 'Sprint 3', goal: '', startDate: null, endDate: null, state: 'ACTIVE' }]
          : [],
      )
    }),
  )
  const user = userEvent.setup()
  renderApp('/')

  expect(await screen.findByRole('link', { name: /Mobile client.*Sprint 3/ })).toBeInTheDocument()
  expect(await screen.findByRole('link', { name: /Shop.*No active sprint/ })).toBeInTheDocument()

  await user.keyboard('/')
  const search = screen.getByRole('textbox', { name: 'Search' })
  expect(search).toHaveFocus()
  await user.type(search, 'app')
  await waitFor(() => expect(screen.queryByRole('link', { name: /Shop/ })).not.toBeInTheDocument())
  expect(screen.getByRole('link', { name: /Mobile client/ })).toBeInTheDocument()

  await user.clear(search)
  await user.type(search, 'sho')
  expect(await screen.findByRole('link', { name: /Shop/ })).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: /Mobile client/ })).not.toBeInTheDocument()

  await user.type(search, 'x')
  expect(await screen.findByText('No projects match your search.')).toBeInTheDocument()
})
