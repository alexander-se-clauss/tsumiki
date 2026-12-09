import { generatedApi, useMoveTicketMutation } from '../../api/api'
import { useAppDispatch } from '../../app/hooks'
import { applyMove, boardQuery, type BoardMove } from './board'

/** Moves a card on the board: the cached board changes at once and is rolled back if the server
 * refuses the move. Resolves to whether the move succeeded. */
export function useBoardMove(projectKey: string) {
  const dispatch = useAppDispatch()
  const [moveTicket] = useMoveTicketMutation()

  return async function move(boardMove: BoardMove): Promise<boolean> {
    const { ticketKey, sprintId, status, afterKey } = boardMove
    const patch = dispatch(
      generatedApi.util.updateQueryData('listTickets', boardQuery(projectKey), (page) =>
        applyMove(page, boardMove),
      ),
    )
    const result = await moveTicket({
      ticketKey,
      moveTicketCommand: { sprintId, status, afterKey },
    })
    if (result.error) {
      patch.undo()
    }
    return !result.error
  }
}
