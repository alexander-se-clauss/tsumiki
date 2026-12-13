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
import { ChecklistProgress } from '../../components/ChecklistProgress'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { ErrorAlert } from '../../components/ErrorAlert'
import { EpicChip } from '../../components/EpicChip'
import { sprintDates } from '../../components/format'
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
    <Paper sx={{ mb: 2.5, overflow: 'hidden' }}>
      <Stack
        direction="row"
        spacing={1.5}
        sx={{ alignItems: 'center', px: 2, py: 1.25, minHeight: 52, bgcolor: 'grey.50' }}
      >
        <Typography variant="h2" sx={{ whiteSpace: 'nowrap' }}>
          {sprint ? sprint.name : 'Backlog'}
        </Typography>
        {sprint?.state === 'ACTIVE' && (
          <Typography
            component="span"
            variant="caption"
            sx={{
              px: 0.75,
              py: 0.25,
              borderRadius: 1,
              fontWeight: 600,
              color: 'primary.main',
              bgcolor: 'rgba(224, 69, 43, 0.08)',
            }}
          >
            Active
          </Typography>
        )}
        <Typography variant="body2" color="text.secondary" sx={{ whiteSpace: 'nowrap' }}>
          {[sprint && sprintDates(sprint), data && countText(tickets.length)]
            .filter(Boolean)
            .join(' · ')}
        </Typography>
        <Box sx={{ flex: 1, minWidth: 0 }}>
          {sprint?.goal && (
            <Tooltip title={sprint.goal}>
              <Typography variant="body2" noWrap>
                {sprint.goal}
              </Typography>
            </Tooltip>
          )}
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
        <Box sx={{ p: 2 }}>
          <ErrorAlert error={error} />
        </Box>
      ) : !data ? (
        <LoadingSkeleton rows={3} />
      ) : (
        <>
          {data.total > data.items.length && (
            <Typography variant="body2" color="text.secondary" sx={{ px: 2, pt: 1 }}>
              Showing the first {data.items.length} of {data.total} tickets.
            </Typography>
          )}
          <Droppable droppableId={sectionId(sprintId)}>
            {(provided, snapshot) => (
              <Box
                ref={provided.innerRef}
                {...provided.droppableProps}
                sx={{
                  minHeight: 44,
                  borderTop: 1,
                  borderColor: 'divider',
                  bgcolor: snapshot.isDraggingOver ? 'grey.50' : undefined,
                }}
              >
                {rows.map((ticket, index) => (
                  <TicketRow key={ticket.key} ticket={ticket} index={index} />
                ))}
                {provided.placeholder}
                {rows.length === 0 && !snapshot.isDraggingOver && (
                  <Typography
                    color="text.secondary"
                    variant="body2"
                    sx={{ py: 1.5, textAlign: 'center' }}
                  >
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
            px: 2,
            minHeight: 40,
            borderBottom: 1,
            borderColor: 'divider',
            bgcolor: 'background.paper',
            cursor: 'pointer',
            boxShadow: snapshot.isDragging ? '0 8px 24px rgba(28, 27, 26, 0.12)' : undefined,
            '&:hover': { bgcolor: 'grey.50' },
          }}
        >
          <TypeIcon type={ticket.type} />
          <Box sx={{ width: 72, flexShrink: 0 }}>
            <TicketKey ticketKey={ticket.key} />
          </Box>
          <Typography noWrap sx={{ flex: 1 }}>
            {ticket.title}
          </Typography>
          {ticket.epic && <EpicChip epic={ticket.epic} maxWidth={220} />}
          <ChecklistProgress checklist={ticket.checklist} />
          <PriorityIcon priority={ticket.priority} />
          <Box sx={{ width: 24, display: 'flex' }}>
            {ticket.assignee && (
              <Tooltip title={ticket.assignee.name}>
                <span>
                  <UserAvatar user={ticket.assignee} size={24} />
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
