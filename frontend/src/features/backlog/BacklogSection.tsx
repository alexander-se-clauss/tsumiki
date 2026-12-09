import { Draggable, Droppable } from '@hello-pangea/dnd'
import Delete from '@mui/icons-material/Delete'
import Edit from '@mui/icons-material/Edit'
import { Box, Button, IconButton, Paper, Stack, Tooltip, Typography } from '@mui/material'
import { useState } from 'react'
import { useNavigate } from 'react-router'
import {
  listPolling,
  useDeleteSprintMutation,
  useListTicketsQuery,
  useStartSprintMutation,
  type SprintView,
  type TicketSummary,
} from '../../api/api'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { ErrorAlert } from '../../components/ErrorAlert'
import { formatDate } from '../../components/format'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'
import { PriorityIcon } from '../../components/PriorityIcon'
import { StatusChip } from '../../components/StatusChip'
import { TicketKey } from '../../components/TicketKey'
import { TypeIcon } from '../../components/TypeIcon'
import { UserAvatar } from '../../components/UserLabel'
import { CompleteSprintDialog } from './CompleteSprintDialog'
import { InlineCreate } from './InlineCreate'
import { sectionId, sectionQuery, visibleTickets, type BacklogFilters } from './planning'
import { SprintDialog } from './SprintDialog'

type Props = {
  projectKey: string
  /** The sprint of this section, or `null` for the backlog. */
  sprint: SprintView | null
  plannedSprints: SprintView[]
  filters: BacklogFilters
  /** Polling pauses during a drag, so a refresh cannot move rows under the pointer. */
  polling: boolean
}

type Dialog = 'edit' | 'start' | 'complete' | 'delete'

/** A sprint or the backlog: header, ticket rows as drop target, and inline ticket creation. */
export function BacklogSection({ projectKey, sprint, plannedSprints, filters, polling }: Props) {
  const sprintId = sprint?.id ?? null
  const { data, error } = useListTicketsQuery(sectionQuery(projectKey, sprintId), {
    ...listPolling,
    pollingInterval: polling ? listPolling.pollingInterval : 0,
  })
  const [dialog, setDialog] = useState<Dialog | null>(null)
  const tickets = data?.items.filter((t) => t.type !== 'EPIC') ?? []
  const rows = data ? visibleTickets(data.items, filters) : []

  return (
    <Paper variant="outlined" sx={{ p: 2, mb: 3 }}>
      <Stack direction="row" spacing={2} sx={{ alignItems: 'flex-start', mb: 1 }}>
        <Box sx={{ flex: 1 }}>
          <Typography variant="h3" component="h2">
            {sprint ? sprint.name : 'Backlog'}
            {sprint?.state === 'ACTIVE' && (
              <Typography component="span" color="primary" sx={{ ml: 1, fontWeight: 500 }}>
                Active
              </Typography>
            )}
          </Typography>
          <Typography variant="body2" color="text.secondary">
            {[dates(sprint), data && countText(tickets.length)].filter(Boolean).join(' · ')}
          </Typography>
          {sprint?.goal && <Typography sx={{ mt: 0.5 }}>{sprint.goal}</Typography>}
        </Box>
        {sprint && (
          <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
            {sprint.state === 'ACTIVE' ? (
              <Button variant="outlined" onClick={() => setDialog('complete')} disabled={!data}>
                Complete sprint
              </Button>
            ) : (
              <Button variant="outlined" onClick={() => setDialog('start')}>
                Start sprint
              </Button>
            )}
            <Tooltip title="Edit sprint">
              <IconButton aria-label="Edit sprint" onClick={() => setDialog('edit')}>
                <Edit fontSize="small" />
              </IconButton>
            </Tooltip>
            {sprint.state === 'PLANNED' && (
              <Tooltip title="Delete sprint">
                <IconButton aria-label="Delete sprint" onClick={() => setDialog('delete')}>
                  <Delete fontSize="small" />
                </IconButton>
              </Tooltip>
            )}
          </Stack>
        )}
      </Stack>
      {error ? (
        <ErrorAlert error={error} />
      ) : !data ? (
        <LoadingSkeleton rows={3} />
      ) : (
        <>
          {data.total > data.items.length && (
            <Typography variant="body2" color="text.secondary">
              Showing the first {data.items.length} of {data.total} tickets.
            </Typography>
          )}
          <Droppable droppableId={sectionId(sprintId)}>
            {(provided, snapshot) => (
              <Box
                ref={provided.innerRef}
                {...provided.droppableProps}
                sx={{
                  minHeight: 48,
                  borderRadius: 1,
                  bgcolor: snapshot.isDraggingOver ? 'action.hover' : undefined,
                }}
              >
                {rows.map((ticket, index) => (
                  <TicketRow key={ticket.key} ticket={ticket} index={index} />
                ))}
                {provided.placeholder}
                {rows.length === 0 && !snapshot.isDraggingOver && (
                  <Typography color="text.secondary" sx={{ py: 1.5, textAlign: 'center' }}>
                    {emptyText(sprint, tickets.length > 0)}
                  </Typography>
                )}
              </Box>
            )}
          </Droppable>
        </>
      )}
      <InlineCreate projectKey={projectKey} sprintId={sprintId} />
      {sprint && dialog === 'edit' && (
        <SprintDialog projectKey={projectKey} sprint={sprint} onClose={() => setDialog(null)} />
      )}
      {sprint && dialog === 'start' && (
        <StartSprintDialog sprint={sprint} onClose={() => setDialog(null)} />
      )}
      {sprint && dialog === 'complete' && (
        <CompleteSprintDialog
          sprint={sprint}
          openCount={tickets.filter((t) => t.status !== 'DONE').length}
          plannedSprints={plannedSprints}
          onClose={() => setDialog(null)}
        />
      )}
      {sprint && dialog === 'delete' && (
        <DeleteSprintDialog
          sprint={sprint}
          ticketCount={tickets.length}
          onClose={() => setDialog(null)}
        />
      )}
    </Paper>
  )
}

function TicketRow({ ticket, index }: { ticket: TicketSummary; index: number }) {
  const navigate = useNavigate()
  return (
    <Draggable draggableId={ticket.key} index={index}>
      {(provided, snapshot) => (
        <Stack
          ref={provided.innerRef}
          {...provided.draggableProps}
          {...provided.dragHandleProps}
          direction="row"
          spacing={1.5}
          onClick={() => navigate(`/t/${ticket.key}`)}
          sx={{
            alignItems: 'center',
            px: 1,
            py: 0.75,
            borderBottom: 1,
            borderColor: 'divider',
            bgcolor: 'background.paper',
            cursor: 'pointer',
            boxShadow: snapshot.isDragging ? 3 : undefined,
            '&:hover': { bgcolor: 'action.hover' },
          }}
        >
          <TypeIcon type={ticket.type} />
          <TicketKey ticketKey={ticket.key} />
          <Typography noWrap sx={{ flex: 1 }}>
            {ticket.title}
          </Typography>
          {ticket.epic && (
            <Typography
              variant="body2"
              noWrap
              sx={{ px: 1, borderRadius: 1, bgcolor: '#ede9fe', color: '#5b21b6', maxWidth: 180 }}
            >
              {ticket.epic.title}
            </Typography>
          )}
          <PriorityIcon priority={ticket.priority} />
          <Box sx={{ width: 22 }}>
            {ticket.assignee && (
              <Tooltip title={ticket.assignee.name}>
                <span>
                  <UserAvatar user={ticket.assignee} />
                </span>
              </Tooltip>
            )}
          </Box>
          <Box sx={{ width: 96, textAlign: 'right' }}>
            <StatusChip status={ticket.status} />
          </Box>
        </Stack>
      )}
    </Draggable>
  )
}

function StartSprintDialog({ sprint, onClose }: { sprint: SprintView; onClose: () => void }) {
  const [startSprint, { isLoading, error }] = useStartSprintMutation()
  return (
    <ConfirmDialog
      open
      title={`Start ${sprint.name}?`}
      confirmLabel="Start sprint"
      color="primary"
      busy={isLoading}
      onConfirm={async () => {
        if (!(await startSprint({ id: sprint.id })).error) {
          onClose()
        }
      }}
      onClose={onClose}
    >
      <ErrorAlert error={error} />
      {!error && 'The sprint becomes the active sprint shown on the board.'}
    </ConfirmDialog>
  )
}

type DeleteProps = { sprint: SprintView; ticketCount: number; onClose: () => void }

function DeleteSprintDialog({ sprint, ticketCount, onClose }: DeleteProps) {
  const [deleteSprint, { isLoading, error }] = useDeleteSprintMutation()
  return (
    <ConfirmDialog
      open
      title={`Delete ${sprint.name}?`}
      confirmLabel="Delete"
      busy={isLoading}
      onConfirm={async () => {
        if (!(await deleteSprint({ id: sprint.id })).error) {
          onClose()
        }
      }}
      onClose={onClose}
    >
      <ErrorAlert error={error} />
      {!error &&
        (ticketCount > 0
          ? `Its ${countText(ticketCount)} return to the backlog.`
          : 'The sprint has no tickets.')}
    </ConfirmDialog>
  )
}

function countText(count: number): string {
  return count === 1 ? '1 ticket' : `${count} tickets`
}

function dates(sprint: SprintView | null): string | undefined {
  if (!sprint?.startDate && !sprint?.endDate) {
    return undefined
  }
  const start = sprint.startDate ? formatDate(sprint.startDate) : 'no start'
  const end = sprint.endDate ? formatDate(sprint.endDate) : 'no end'
  return `${start} – ${end}`
}

function emptyText(sprint: SprintView | null, filtered: boolean): string {
  if (filtered) {
    return 'No tickets match the filters.'
  }
  if (!sprint) {
    return 'The backlog is empty. Create a ticket below.'
  }
  return sprint.state === 'ACTIVE'
    ? 'No tickets in this sprint. Drag tickets here from the backlog or a planned sprint.'
    : 'Plan this sprint by dragging tickets here from the backlog.'
}
