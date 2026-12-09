import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw/http'
import { describe, expect, it } from 'vitest'
import type { PageViewTicketSummary } from '../../api/api'
import { renderApp } from '../../test/renderApp'
import { server } from '../../test/server'
import { projectHandlers, ticket } from '../../test/tickets'

describe('tickets tab', () => {
  it('sends filters and paging as query params', async () => {
    const queries: URLSearchParams[] = []
    server.use(
      ...projectHandlers(),
      http.get('/api/projects/APP/tickets', ({ request }) => {
        queries.push(new URL(request.url).searchParams)
        const page: PageViewTicketSummary = { items: [ticket()], page: 0, size: 50, total: 120 }
        return HttpResponse.json(page)
      }),
    )
    const user = userEvent.setup()
    const router = renderApp('/p/APP')

    expect(await screen.findByText('Fix login')).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/p/APP/tickets')
    expect(queries.at(-1)?.toString()).toBe('sort=order&page=0&size=50')

    await user.click(screen.getByRole('button', { name: 'Go to next page' }))
    await waitFor(() => expect(queries.at(-1)?.get('page')).toBe('1'))

    await user.click(screen.getByRole('combobox', { name: 'Status' }))
    await user.click(screen.getByRole('option', { name: 'In progress' }))
    await user.click(screen.getByRole('option', { name: 'Review' }))
    await user.keyboard('{Escape}')
    await user.click(screen.getByRole('combobox', { name: 'Assignee' }))
    await user.click(screen.getByRole('option', { name: 'Me' }))
    await user.type(screen.getByRole('textbox', { name: 'Search' }), 'login')
    await user.click(screen.getByRole('button', { name: 'Updated' }))

    await waitFor(() => expect(queries.at(-1)?.get('q')).toBe('login'))
    const last = queries.at(-1)
    expect(last?.getAll('status')).toEqual(['IN_PROGRESS', 'REVIEW'])
    expect(last?.get('assignee')).toBe('me')
    expect(last?.get('sort')).toBe('updated')
    expect(last?.get('page')).toBe('0')
    expect(router.state.location.search).toContain('status=IN_PROGRESS&status=REVIEW')

    await user.click(screen.getByText('Fix login'))
    expect(router.state.location.pathname).toBe('/t/APP-1')
  })
})
