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
