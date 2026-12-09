import type { DropResult } from '@hello-pangea/dnd'
import type { ListTicketsApiArg, PageViewTicketSummary, TicketSummary } from '../../api/api'
import { STATUSES, type Status } from '../../components/ticketMeta'
import { afterKeyFor, insertTicket, removeTicket, SECTION_SIZE } from '../backlog/planning'

/** The tickets of the active sprint. The optimistic move update addresses the cache with it too. */
export function boardQuery(projectKey: string): ListTicketsApiArg {
  return { key: projectKey, sprint: 'active', sort: 'order', size: SECTION_SIZE }
}

export type Lanes = Record<Status, TicketSummary[]>

export type BoardMove = {
  ticketKey: string
  sprintId: number
  status: Status
  afterKey: string | undefined
}

/** One lane per status in workflow order, each ordered by `sortOrder`. */
export function groupLanes(items: TicketSummary[]): Lanes {
  const sorted = [...items].sort((a, b) => a.sortOrder - b.sortOrder)
  return Object.fromEntries(
    STATUSES.map((status) => [status, sorted.filter((t) => t.status === status)]),
  ) as Lanes
}

/**
 * The move request for a drop on the board, or undefined if nothing changes. The lane is the
 * status; the ticket goes directly after the visible card above it. The API orders the whole
 * sprint, so "after the card above" (or the top of the sprint) also places it within the lane.
 */
export function boardMove(
  lanes: Lanes,
  { draggableId, source, destination }: Pick<DropResult, 'draggableId' | 'source' | 'destination'>,
  sprintId: number,
): BoardMove | undefined {
  if (
    !destination ||
    (destination.droppableId === source.droppableId && destination.index === source.index)
  ) {
    return undefined
  }
  const status = destination.droppableId as Status
  return {
    ticketKey: draggableId,
    sprintId,
    status,
    afterKey: afterKeyFor(lanes[status], draggableId, destination.index),
  }
}

/** Applies a move to the cached board page: new status, placed after `afterKey` or at the top. */
export function applyMove(page: PageViewTicketSummary, { ticketKey, status, afterKey }: BoardMove) {
  const ticket = removeTicket(page, ticketKey)
  if (ticket) {
    ticket.status = status
    insertTicket(page, ticket, afterKey)
  }
}
