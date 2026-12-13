import type { TicketDetail } from '../api/api'

export type Status = TicketDetail['status']
export type Priority = TicketDetail['priority']
export type TicketType = TicketDetail['type']

export const STATUSES: Status[] = ['BACKLOG', 'DRAFT', 'ANALYSIS', 'IN_PROGRESS', 'REVIEW', 'DONE']
export const PRIORITIES: Priority[] = ['URGENT', 'HIGH', 'MEDIUM', 'LOW']
export const TYPES: TicketType[] = ['TASK', 'BUG', 'EPIC']

/** Readable label for an enum value: `IN_PROGRESS` → `In progress`. */
export function label(value: string): string {
  return value.charAt(0) + value.slice(1).toLowerCase().replace('_', ' ')
}

const ENUMS: string[] = [...STATUSES, ...PRIORITIES, ...TYPES]

/** A change logged by the server, e.g. "Status: BACKLOG → REVIEW", with readable enum values. */
export function systemCommentText(body: string): string {
  return body.replace(/\b[A-Z][A-Z_]+\b/g, (word) => (ENUMS.includes(word) ? label(word) : word))
}

/** The project key of a ticket key: `APP-42` → `APP` (project keys contain no dash). */
export function projectKeyOf(ticketKey: string): string {
  return ticketKey.split('-')[0]
}

export function isEpicReadyToClose({ status, progress }: TicketDetail): boolean {
  return (
    status !== 'DONE' && progress !== null && progress.total > 0 && progress.done === progress.total
  )
}

/** One soft tone per status: `dot` for markers, `bg`/`fg` for chips. */
export const STATUS_COLORS: Record<Status, { dot: string; bg: string; fg: string }> = {
  BACKLOG: { dot: '#b5b1ab', bg: '#f1efec', fg: '#57534e' },
  DRAFT: { dot: '#d9a63a', bg: '#fbf3df', fg: '#80591a' },
  ANALYSIS: { dot: '#4f8fc0', bg: '#e8f1f8', fg: '#2c5a80' },
  IN_PROGRESS: { dot: '#3d5ccc', bg: '#e9edfa', fg: '#2c3f8c' },
  REVIEW: { dot: '#9a5cc4', bg: '#f3ebf8', fg: '#653a82' },
  DONE: { dot: '#4c9a6a', bg: '#e6f2ea', fg: '#2d6544' },
}
