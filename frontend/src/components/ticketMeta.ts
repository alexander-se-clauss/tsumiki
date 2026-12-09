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

/** The project key of a ticket key: `APP-42` → `APP` (project keys contain no dash). */
export function projectKeyOf(ticketKey: string): string {
  return ticketKey.split('-')[0]
}
