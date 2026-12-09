import { current } from '@reduxjs/toolkit'
import { generatedApi, useMoveTicketMutation, type PageViewTicketSummary } from '../../api/api'
import { useAppDispatch } from '../../app/hooks'
import { insertTicket, removeTicket, sectionQuery } from './planning'

type Move = {
  ticketKey: string
  fromSprintId: number | null
  toSprintId: number | null
  afterKey: string | undefined
}

/** Moves a ticket between or within sections: the cached sections change at once and are rolled
 * back if the server refuses the move. Resolves to whether the move succeeded. */
export function useMoveTicket(projectKey: string) {
  const dispatch = useAppDispatch()
  const [moveTicket] = useMoveTicketMutation()

  function updateSection(sprintId: number | null, recipe: (page: PageViewTicketSummary) => void) {
    const query = sectionQuery(projectKey, sprintId)
    return dispatch(generatedApi.util.updateQueryData('listTickets', query, recipe))
  }

  async function move({ ticketKey, fromSprintId, toSprintId, afterKey }: Move): Promise<boolean> {
    let ticket: PageViewTicketSummary['items'][number] | undefined
    const patches = [
      updateSection(fromSprintId, (page) => {
        const removed = removeTicket(page, ticketKey)
        // A plain copy: the draft is revoked when the update ends.
        ticket = removed && current(removed)
      }),
    ]
    if (ticket) {
      const moved = { ...ticket, sprintId: toSprintId }
      patches.push(updateSection(toSprintId, (page) => insertTicket(page, moved, afterKey)))
    }
    const result = await moveTicket({
      ticketKey,
      moveTicketCommand: { sprintId: toSprintId, afterKey },
    })
    if (result.error) {
      patches.reverse().forEach((patch) => patch.undo())
    }
    return !result.error
  }

  return move
}
