import type { ListTicketsApiArg, PageViewTicketSummary, TicketSummary } from '../../api/api'

/** The most tickets a section loads (the API's maximum page size). */
export const SECTION_SIZE = 200

const BACKLOG = 'backlog'

/** Droppable id of a section: `backlog` or the sprint id. */
export function sectionId(sprintId: number | null): string {
  return sprintId === null ? BACKLOG : String(sprintId)
}

export function sprintIdOf(sectionId: string): number | null {
  return sectionId === BACKLOG ? null : Number(sectionId)
}

/** The list query of a section. The optimistic move update addresses the cache with it too. */
export function sectionQuery(projectKey: string, sprintId: number | null): ListTicketsApiArg {
  return { key: projectKey, sprint: sectionId(sprintId), sort: 'order', size: SECTION_SIZE }
}

export type BacklogFilters = {
  q: string
  /** User id, `none` or empty for any; `me` is resolved to an id by the caller. */
  assignee: string
  /** Epic key, `none` or empty for any. */
  epic: string
  hideDone: boolean
}

/** The rows a section shows. Epics live in the backlog context but are managed in the Epics tab. */
export function visibleTickets(items: TicketSummary[], filters: BacklogFilters): TicketSummary[] {
  const q = filters.q.trim().toLowerCase()
  return items.filter(
    (t) =>
      t.type !== 'EPIC' &&
      !(filters.hideDone && t.status === 'DONE') &&
      matches(filters.assignee, t.assignee ? String(t.assignee.id) : null) &&
      matches(filters.epic, t.epic?.key ?? null) &&
      (!q || t.key.toLowerCase().includes(q) || t.title.toLowerCase().includes(q)),
  )
}

function matches(filter: string, value: string | null): boolean {
  return !filter || (filter === 'none' ? value === null : filter === value)
}

/**
 * The `afterKey` for dropping `ticketKey` at `index` of the visible target rows (`index` counts
 * the rows without the dragged one, as the drag and drop library reports it). Rows hidden by
 * filters are ignored: the ticket lands directly after the visible row above it, or at the top.
 */
export function afterKeyFor(
  visibleTarget: TicketSummary[],
  ticketKey: string,
  index: number,
): string | undefined {
  const others = visibleTarget.filter((t) => t.key !== ticketKey)
  return index > 0 ? others[index - 1]?.key : undefined
}

/** Removes a ticket from a cached section page and returns it. */
export function removeTicket(page: PageViewTicketSummary, ticketKey: string) {
  const index = page.items.findIndex((t) => t.key === ticketKey)
  if (index < 0) {
    return undefined
  }
  page.total -= 1
  return page.items.splice(index, 1)[0]
}

/** Inserts a ticket into a cached section page directly after `afterKey`, or at the top. */
export function insertTicket(
  page: PageViewTicketSummary,
  ticket: TicketSummary,
  afterKey: string | undefined,
) {
  const index = afterKey ? page.items.findIndex((t) => t.key === afterKey) + 1 : 0
  page.items.splice(index, 0, ticket)
  page.total += 1
}
