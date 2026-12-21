import { DragDropContext, type DropResult } from '@hello-pangea/dnd'
import {
  Box,
  Button,
  Chip,
  FormControlLabel,
  Link,
  Stack,
  Switch,
  Popover,
  Typography,
} from '@mui/material'
import type { SerializedError } from '@reduxjs/toolkit'
import type { FetchBaseQueryError } from '@reduxjs/toolkit/query'
import { useState } from 'react'
import { Link as RouterLink, useSearchParams } from 'react-router'
import {
  listPolling,
  useListSprintsQuery,
  useListTicketsQuery,
  useMeQuery,
  type SprintView,
} from '../../api/api'
import { ErrorAlert } from '../../components/ErrorAlert'
import { ErrorSnackbar } from '../../components/ErrorSnackbar'
import { daysLeft, sprintDates } from '../../components/format'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'
import { PageHeader } from '../../components/PageHeader'
import { STATUSES } from '../../components/ticketMeta'
import { CompleteSprintDialog } from '../backlog/CompleteSprintDialog'
import { visibleTickets } from '../backlog/planning'
import { AssigneeFilter, EpicFilter, SearchFilter } from '../tickets/TicketFilters'
import { useSetFilter } from '../tickets/useSetFilter'
import { boardMove, boardQuery, groupLanes } from './board'
import { BoardLane } from './BoardLane'
import { useBoardMove } from './useBoardMove'

/** The active sprint as one lane per status; cards are dragged between lanes to change status. */
export function BoardTab({ projectKey }: { projectKey: string }) {
  const { data: sprints, error } = useListSprintsQuery({ key: projectKey }, listPolling)

  if (error) {
    return <ErrorAlert error={error} />
  }
  if (!sprints) {
    return <LoadingSkeleton rows={5} />
  }
  const active = sprints.find((s) => s.state === 'ACTIVE')
  if (!active) {
    return (
      <Box sx={{ py: 10, textAlign: 'center' }}>
        <Typography variant="h1" component="h2" sx={{ mb: 1 }}>
          No active sprint
        </Typography>
        <Typography color="textSecondary">
          The board shows the active sprint.{' '}
          <Link component={RouterLink} to={`/p/${projectKey}/backlog`}>
            Start a sprint
          </Link>{' '}
          in the backlog.
        </Typography>
      </Box>
    )
  }
  return (
    <SprintBoard
      projectKey={projectKey}
      sprint={active}
      plannedSprints={sprints.filter((s) => s.state === 'PLANNED')}
    />
  )
}

type Props = { projectKey: string; sprint: SprintView; plannedSprints: SprintView[] }

function SprintBoard({ projectKey, sprint, plannedSprints }: Props) {
  const [params] = useSearchParams()
  const setFilter = useSetFilter()
  const { data: me } = useMeQuery()
  const [dragging, setDragging] = useState(false)
  const [completing, setCompleting] = useState(false)
  const [moveError, setMoveError] = useState<FetchBaseQueryError | SerializedError>()
  const move = useBoardMove(projectKey)
  // Polling pauses during a drag, so a refresh cannot move cards under the pointer.
  const { data, error } = useListTicketsQuery(boardQuery(projectKey), {
    ...listPolling,
    pollingInterval: dragging ? 0 : listPolling.pollingInterval,
  })

  const assignee = params.get('assignee') ?? ''
  const lanes = groupLanes(
    visibleTickets(data?.items ?? [], {
      q: params.get('q') ?? '',
      assignee: assignee === 'me' ? String(me?.id) : assignee,
      epic: params.get('epic') ?? '',
      hideDone: false,
    }),
  )

  async function drop(result: DropResult) {
    setDragging(false)
    const request = boardMove(lanes, result, sprint.id)
    if (request) {
      setMoveError(await move(request))
    }
  }

  const items = data?.items ?? []
  const done = items.filter((t) => t.status === 'DONE').length
  const dates = sprintDates(sprint)
  const [detailsAnchor, setDetailsAnchor] = useState<HTMLButtonElement | null>(null)

  return (
    <>
      <PageHeader
        title={sprint.name}
        meta={
          <Stack direction="row" sx={{ gap: 1, alignItems: 'center', whiteSpace: 'nowrap' }}>
            {data && (
              <Chip
                size="small"
                color="success"
                variant="outlined"
                label={`${done}/${items.length} done`}
              />
            )}
            {sprint.endDate && <span>{daysLeft(sprint.endDate)}</span>}
            {(dates || sprint.goal) && (
              <>
                <Button
                  size="small"
                  aria-label="Sprint details"
                  aria-expanded={Boolean(detailsAnchor)}
                  aria-haspopup="dialog"
                  onClick={(event) => setDetailsAnchor(event.currentTarget)}
                >
                  Details
                </Button>
                <Popover
                  open={Boolean(detailsAnchor)}
                  anchorEl={detailsAnchor}
                  anchorOrigin={{ vertical: 'bottom', horizontal: 'left' }}
                  onClose={() => setDetailsAnchor(null)}
                  slotProps={{ paper: { role: 'dialog', 'aria-label': 'Sprint details' } }}
                >
                  <Stack spacing={1} sx={{ p: 2, maxWidth: 360, overflowWrap: 'anywhere' }}>
                    {dates && (
                      <Typography variant="body2" color="textSecondary">
                        {dates}
                      </Typography>
                    )}
                    {sprint.goal && (
                      <Typography sx={{ whiteSpace: 'pre-wrap' }}>{sprint.goal}</Typography>
                    )}
                  </Stack>
                </Popover>
              </>
            )}
          </Stack>
        }
        actions={
          <Button variant="outlined" onClick={() => setCompleting(true)} disabled={!data}>
            Complete sprint
          </Button>
        }
      >
        <SearchFilter />
        <AssigneeFilter projectKey={projectKey} />
        <EpicFilter projectKey={projectKey} />
        <FormControlLabel
          label="Only my tickets"
          sx={{ mx: 0.5, '& .MuiFormControlLabel-label': { typography: 'body2' } }}
          control={
            <Switch
              size="small"
              checked={assignee === 'me'}
              onChange={(e) => setFilter('assignee', e.target.checked ? ['me'] : [])}
            />
          }
        />
      </PageHeader>
      {error ? (
        <ErrorAlert error={error} />
      ) : !data ? (
        <LoadingSkeleton rows={5} />
      ) : (
        <>
          {data.items.length === 0 && (
            <Typography color="textSecondary" sx={{ mb: 1.5 }}>
              This sprint has no tickets yet. Plan tickets into it in the{' '}
              <Link component={RouterLink} to={`/p/${projectKey}/backlog`}>
                backlog
              </Link>
              .
            </Typography>
          )}
          {data.total > data.items.length && (
            <Typography variant="body2" color="textSecondary" sx={{ mb: 1.5 }}>
              Showing the first {data.items.length} of {data.total} tickets.
            </Typography>
          )}
          <DragDropContext onDragStart={() => setDragging(true)} onDragEnd={drop}>
            {/* The lanes fill the rest of the window; only the lanes scroll (one scroll parent for dnd). */}
            <Box sx={{ flex: 1, minHeight: 0, display: 'flex', gap: 1 }}>
              {STATUSES.map((status) => (
                <BoardLane key={status} status={status} tickets={lanes[status]} />
              ))}
            </Box>
          </DragDropContext>
        </>
      )}
      {completing && data && (
        <CompleteSprintDialog
          sprint={sprint}
          openCount={data.items.filter((t) => t.status !== 'DONE').length}
          plannedSprints={plannedSprints}
          onClose={() => setCompleting(false)}
        />
      )}
      <ErrorSnackbar
        message="The ticket could not be moved."
        error={moveError}
        onClose={() => setMoveError(undefined)}
      />
    </>
  )
}
