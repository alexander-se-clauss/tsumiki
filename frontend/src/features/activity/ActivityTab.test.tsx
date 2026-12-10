import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw/http'
import { describe, expect, it } from 'vitest'
import type { ActivityItem } from '../../api/api'
import { renderApp } from '../../test/renderApp'
import { admin, server } from '../../test/server'
import { agent, projectHandlers } from '../../test/tickets'

function item(id: number, key: string, comment: Partial<ActivityItem['comment']>): ActivityItem {
  return {
    ticket: { key, type: 'TASK', title: `Title of ${key}` },
    comment: {
      id,
      ticketKey: key,
      kind: 'USER',
      author: admin,
      body: '',
      createdAt: '2026-12-08T10:00:00Z',
      updatedAt: '2026-12-08T10:00:00Z',
      ...comment,
    },
  }
}

describe('activity tab', () => {
  it('lists comments and changes with links to their tickets and loads more', async () => {
    const pages = [
      [
        item(3, 'APP-2', { kind: 'SYSTEM', author: agent, body: 'Status: ANALYSIS → IN_PROGRESS' }),
        item(2, 'APP-1', { body: 'Looks **good**' }),
      ],
      [item(1, 'APP-1', { body: 'Oldest comment' })],
    ]
    server.use(
      ...projectHandlers(),
      http.get('/api/projects/APP/activity', ({ request }) => {
        const page = Number(new URL(request.url).searchParams.get('page'))
        return HttpResponse.json({ items: pages[page], page, size: 50, total: 51 })
      }),
    )
    renderApp('/p/APP/activity')

    const [change, comment] = await screen.findAllByRole('article')
    expect(within(change).getByText('Claude Code')).toBeInTheDocument()
    expect(within(change).getByText('Status: Analysis → In progress')).toBeInTheDocument()
    expect(within(change).getByRole('link', { name: 'APP-2 Title of APP-2' })).toHaveAttribute(
      'href',
      '/t/APP-2',
    )
    expect(within(comment).getByText('good').tagName).toBe('STRONG')

    await userEvent.click(screen.getByRole('button', { name: 'Load more' }))
    expect(await screen.findByText('Oldest comment')).toBeInTheDocument()
    expect(screen.getAllByRole('article')).toHaveLength(3)
    expect(screen.queryByRole('button', { name: 'Load more' })).not.toBeInTheDocument()
  })
})
