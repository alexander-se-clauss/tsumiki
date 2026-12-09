import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw/http'
import { afterEach, describe, expect, it } from 'vitest'
import { renderApp } from '../../test/renderApp'
import { admin, problem, server } from '../../test/server'

const project = { key: 'APP', name: 'My App', description: '', createdAt: '2026-12-01T10:00:00Z' }

/** Behaves like the real backend: any API response hands out the CSRF token cookie (set here
 * directly, as the browser would), and login without the matching header is rejected. */
function backend(password: string) {
  let loggedIn = false
  server.use(
    http.get('/api/auth/me', () => {
      document.cookie = 'XSRF-TOKEN=csrf-1'
      return loggedIn ? HttpResponse.json(admin) : problem(401, 'Unauthorized')
    }),
    http.post('/api/auth/login', async ({ request }) => {
      if (request.headers.get('X-XSRF-TOKEN') !== 'csrf-1') {
        return problem(403, 'Forbidden')
      }
      const body = (await request.json()) as { login: string; password: string }
      loggedIn = body.login === admin.login && body.password === password
      return loggedIn ? HttpResponse.json(admin) : problem(401, 'Unauthorized')
    }),
    http.get('/api/projects', () => HttpResponse.json([project])),
    http.get('/api/projects/APP', () => HttpResponse.json(project)),
  )
}

async function signIn(password: string) {
  const user = userEvent.setup()
  await user.type(await screen.findByLabelText(/Login/), admin.login)
  await user.type(screen.getByLabelText(/Password/), password)
  await user.click(screen.getByRole('button', { name: 'Sign in' }))
}

describe('authentication', () => {
  afterEach(() => {
    document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT'
  })

  it('redirects to the login page when not authenticated', async () => {
    backend('secret123')

    const router = renderApp('/')

    expect(await screen.findByRole('button', { name: 'Sign in' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/login')
  })

  it('returns to the originally requested page after login', async () => {
    backend('secret123')
    const router = renderApp('/p/APP/tickets')

    await signIn('secret123')

    expect(await screen.findByRole('heading', { name: 'Tickets' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /My App/ })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/p/APP/tickets')
  })

  it('fetches the CSRF token before logging in from a freshly opened login page', async () => {
    backend('secret123')
    const router = renderApp('/login')

    await signIn('secret123')

    expect(await screen.findByRole('heading', { name: 'Projects' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/')
  })

  it('shows an error for a wrong password', async () => {
    backend('secret123')
    const router = renderApp('/')

    await signIn('wrong')

    expect(await screen.findByText('Wrong login or password.')).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/login')
  })
})
