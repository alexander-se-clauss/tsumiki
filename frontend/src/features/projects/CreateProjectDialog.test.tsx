import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw/http'
import { afterEach, describe, expect, it } from 'vitest'
import type { CreateProjectCommand, ProjectView } from '../../api/api'
import { renderApp } from '../../test/renderApp'
import { admin, server } from '../../test/server'

describe('create project dialog', () => {
  afterEach(() => {
    document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT'
  })

  it('validates the key and creates the project with the CSRF header', async () => {
    document.cookie = 'XSRF-TOKEN=csrf-123'
    const projects: ProjectView[] = []
    const csrfHeaders: (string | null)[] = []
    server.use(
      http.get('/api/auth/me', () => HttpResponse.json(admin)),
      http.get('/api/projects', () => HttpResponse.json(projects)),
      http.post('/api/projects', async ({ request }) => {
        csrfHeaders.push(request.headers.get('X-XSRF-TOKEN'))
        const command = (await request.json()) as CreateProjectCommand
        const created = { description: '', ...command, createdAt: '2026-12-09T10:00:00Z' }
        projects.push(created)
        return HttpResponse.json(created, { status: 201 })
      }),
      http.get('/api/projects/APP', () => HttpResponse.json(projects[0])),
    )
    const user = userEvent.setup()
    const router = renderApp('/')
    expect(await screen.findByText(/No projects yet/)).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Create project' }))
    await user.type(screen.getByLabelText(/Key/), 'a')
    await user.type(screen.getByLabelText(/Name/), 'My App')
    await user.click(screen.getByRole('button', { name: 'Create' }))

    expect(screen.getByText(/2 to 10 characters/)).toBeInTheDocument()
    expect(csrfHeaders).toHaveLength(0)

    await user.type(screen.getByLabelText(/Key/), 'pp')
    await user.click(screen.getByRole('button', { name: 'Create' }))

    expect(await screen.findByRole('button', { name: /My App/ })).toBeInTheDocument()
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    await waitFor(() => expect(router.state.location.pathname).toBe('/p/APP/board'))
    expect(projects[0]).toMatchObject({ key: 'APP', name: 'My App' })
    expect(csrfHeaders).toEqual(['csrf-123'])
  })
})
