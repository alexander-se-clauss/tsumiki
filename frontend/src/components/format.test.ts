import { describe, expect, it } from 'vitest'
import { formatRelative, formatShortDate } from './format'

describe('formatRelative', () => {
  const now = new Date(2026, 11, 13, 10, 0)
  const ago = (ms: number) => new Date(now.getTime() - ms).toISOString()
  const MINUTE = 60_000
  const HOUR = 60 * MINUTE

  it.each([
    [30_000, 'just now'],
    [5 * MINUTE, '5 minutes ago'],
    [3 * HOUR, '3 hours ago'],
    [23 * HOUR + 59 * MINUTE, '23 hours ago'],
    [26 * HOUR, 'yesterday'],
    [4 * 24 * HOUR, '4 days ago'],
  ])('%i ms ago is "%s"', (ms, expected) => {
    expect(formatRelative(ago(ms), now)).toBe(expected)
  })

  it('shows a short date from a week on', () => {
    const date = new Date(2026, 11, 6, 10, 0)
    expect(formatRelative(date.toISOString(), now)).toBe(formatShortDate(date, now))
  })
})
