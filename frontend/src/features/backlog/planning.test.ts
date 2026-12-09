import { describe, expect, it } from 'vitest'
import type { TicketSummary } from '../../api/api'
import { ticket } from '../../test/tickets'
import { afterKeyFor, visibleTickets } from './planning'

function rows(...keys: string[]): TicketSummary[] {
  return keys.map((key) => ticket({ key }))
}

describe('afterKeyFor', () => {
  const section = rows('APP-1', 'APP-2', 'APP-3')

  it('places a ticket after the row above its drop position within a section', () => {
    // APP-1 dragged down to the end: the other rows are APP-2, APP-3.
    expect(afterKeyFor(section, 'APP-1', 2)).toBe('APP-3')
    // APP-3 dragged up between APP-1 and APP-2.
    expect(afterKeyFor(section, 'APP-3', 1)).toBe('APP-1')
    // APP-2 dragged to the top.
    expect(afterKeyFor(section, 'APP-2', 0)).toBeUndefined()
  })

  it('places a ticket from another section after the row above it, or at the top', () => {
    expect(afterKeyFor(section, 'APP-9', 0)).toBeUndefined()
    expect(afterKeyFor(section, 'APP-9', 1)).toBe('APP-1')
    expect(afterKeyFor(section, 'APP-9', 3)).toBe('APP-3')
    expect(afterKeyFor([], 'APP-9', 0)).toBeUndefined()
  })
})

describe('visibleTickets', () => {
  it('hides epics and applies the filters', () => {
    const items = [
      ticket({ key: 'APP-1', type: 'EPIC' }),
      ticket({ key: 'APP-2', title: 'Old', status: 'DONE' }),
      ticket({ key: 'APP-3', title: 'Login page', assignee: { ...ticket().reporter } }),
      ticket({ key: 'APP-4', title: 'Logout', epic: { key: 'APP-1', title: 'Auth' } }),
    ]
    const none = { q: '', assignee: '', epic: '', hideDone: true }
    const keys = (filters: Partial<typeof none>) =>
      visibleTickets(items, { ...none, ...filters }).map((t) => t.key)

    expect(keys({})).toEqual(['APP-3', 'APP-4'])
    expect(keys({ hideDone: false })).toEqual(['APP-2', 'APP-3', 'APP-4'])
    expect(keys({ q: 'LOGIN' })).toEqual(['APP-3'])
    expect(keys({ q: 'app-4' })).toEqual(['APP-4'])
    expect(keys({ assignee: '1' })).toEqual(['APP-3'])
    expect(keys({ assignee: 'none' })).toEqual(['APP-4'])
    expect(keys({ epic: 'APP-1' })).toEqual(['APP-4'])
    expect(keys({ epic: 'none' })).toEqual(['APP-3'])
  })
})
