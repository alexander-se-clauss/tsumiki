import { useUpdateTicketMutation, type TicketDetail, type UpdateTicketCommand } from '../../api/api'

/** Saves changes to a ticket with its current `version`, so a concurrent change answers 409
 * instead of being overwritten. Resolves to whether the save succeeded. */
export function useTicketUpdate(ticket: TicketDetail | undefined) {
  const [updateTicket, { error, isLoading, reset }] = useUpdateTicketMutation()

  async function save(command: UpdateTicketCommand): Promise<boolean> {
    if (!ticket) {
      return false
    }
    const result = await updateTicket({
      ticketKey: ticket.key,
      updateTicketCommand: { ...command, version: ticket.version },
    })
    return !result.error
  }

  const conflict = Boolean(error && 'status' in error && error.status === 409)
  return { save, saving: isLoading, error, conflict, reset }
}
