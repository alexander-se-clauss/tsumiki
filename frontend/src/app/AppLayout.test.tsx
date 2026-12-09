import { act, screen } from '@testing-library/react'
import { http, HttpResponse } from 'msw/http'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { renderApp } from '../test/renderApp'
import { admin, server } from '../test/server'

vi.mock('../features/admin/UsersPage', () => ({
  UsersPage: () => {
    throw new Error('Broken page')
  },
}))

function signedIn() {
  server.use(
    http.get('/api/auth/me', () => HttpResponse.json(admin)),
    http.get('/api/projects', () => HttpResponse.json([])),
  )
}

function setOnline(online: boolean) {
  vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(online)
  act(() => {
    window.dispatchEvent(new Event(online ? 'online' : 'offline'))
  })
}

describe('app shell', () => {
  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('shows a banner while the browser is offline', async () => {
    signedIn()
    renderApp('/')
    expect(await screen.findByText(/No projects yet/)).toBeInTheDocument()

    setOnline(false)
    expect(screen.getByText(/You are offline/)).toBeInTheDocument()

    setOnline(true)
    expect(screen.queryByText(/You are offline/)).not.toBeInTheDocument()
  })

  it('catches a failing page and keeps the app bar', async () => {
    vi.spyOn(console, 'error').mockImplementation(() => {})
    signedIn()
    renderApp('/admin/users')

    expect(await screen.findByText('Broken page')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Reload' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Tsumiki' })).toBeInTheDocument()
    expect(document.title).toBe('Error · Tsumiki')
  })
})
