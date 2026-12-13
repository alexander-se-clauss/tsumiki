/** Date and time in the browser's locale, e.g. "Dec 9, 2026, 3:30 PM". */
export function formatDateTime(iso: string): string {
  return new Date(iso).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' })
}

/** A short date in the browser's locale: "Dec 9", with the year only if it is not this year. */
export function formatShortDate(date: Date, today = new Date()): string {
  return date.toLocaleDateString(undefined, {
    month: 'short',
    day: 'numeric',
    year: date.getFullYear() === today.getFullYear() ? undefined : 'numeric',
  })
}

const relative = new Intl.RelativeTimeFormat('en', { numeric: 'auto' })

/** "just now", "5 minutes ago", "3 hours ago", "yesterday", "4 days ago", else a short date. */
export function formatRelative(iso: string, now = new Date()): string {
  const date = new Date(iso)
  const minutes = Math.floor((now.getTime() - date.getTime()) / 60_000)
  if (minutes < 1) {
    return 'just now'
  }
  if (minutes < 60) {
    return relative.format(-minutes, 'minute')
  }
  if (minutes < 24 * 60) {
    return relative.format(-Math.floor(minutes / 60), 'hour')
  }
  const days = Math.round((startOfDay(now) - startOfDay(date)) / 86_400_000)
  return days < 7 ? relative.format(-days, 'day') : formatShortDate(date, now)
}

function startOfDay(date: Date): number {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate()).getTime()
}

function parseDate(isoDate: string): Date {
  const [year, month, day] = isoDate.split('-').map(Number)
  return new Date(year, month - 1, day)
}

/** The dates of a sprint ("Dec 1 – no end"), or undefined if it has none. */
export function sprintDates(sprint: {
  startDate: string | null
  endDate: string | null
}): string | undefined {
  if (!sprint.startDate && !sprint.endDate) {
    return undefined
  }
  const start = sprint.startDate ? formatShortDate(parseDate(sprint.startDate)) : 'no start'
  const end = sprint.endDate ? formatShortDate(parseDate(sprint.endDate)) : 'no end'
  return `${start} – ${end}`
}

/** "3 days left", "Ends today" or "2 days overdue" for a sprint end date. */
export function daysLeft(endDate: string, today = new Date()): string {
  const midnight = new Date(today.getFullYear(), today.getMonth(), today.getDate())
  const days = Math.round((parseDate(endDate).getTime() - midnight.getTime()) / 86_400_000)
  if (days === 0) {
    return 'Ends today'
  }
  const count = Math.abs(days) === 1 ? '1 day' : `${Math.abs(days)} days`
  return days > 0 ? `${count} left` : `${count} overdue`
}
