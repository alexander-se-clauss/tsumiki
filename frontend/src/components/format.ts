/** Date and time in the browser's locale, e.g. "Dec 9, 2026, 3:30 PM". */
export function formatDateTime(iso: string): string {
  return new Date(iso).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' })
}

/** A calendar date (`2026-12-09`) in the browser's locale, e.g. "Dec 9, 2026". */
export function formatDate(isoDate: string): string {
  const [year, month, day] = isoDate.split('-').map(Number)
  return new Date(year, month - 1, day).toLocaleDateString(undefined, { dateStyle: 'medium' })
}

/** The dates of a sprint ("Dec 1, 2026 – no end"), or undefined if it has none. */
export function sprintDates(sprint: {
  startDate: string | null
  endDate: string | null
}): string | undefined {
  if (!sprint.startDate && !sprint.endDate) {
    return undefined
  }
  const start = sprint.startDate ? formatDate(sprint.startDate) : 'no start'
  const end = sprint.endDate ? formatDate(sprint.endDate) : 'no end'
  return `${start} – ${end}`
}
