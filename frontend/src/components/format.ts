/** Date and time in the browser's locale, e.g. "Dec 9, 2026, 3:30 PM". */
export function formatDateTime(iso: string): string {
  return new Date(iso).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' })
}
