import { DragDropContext, type DropResult } from '@hello-pangea/dnd'
import { Box, Button, FormControlLabel, Link, Stack, Switch, Typography } from '@mui/material'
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
import { sprintDates } from '../../components/format'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'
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
      <Box sx={{ py: 6, textAlign: 'center' }}>
        <Typography variant="h3" component="h2" sx={{ mb: 1 }}>
          No active sprint
        </Typography>
        <Typography color="text.secondary">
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

  return (
    <>
      <Stack direction="row" spacing={2} sx={{ alignItems: 'flex-start', mb: 2 }}>
        <Box sx={{ flex: 1 }}>
          <Typography variant="h3" component="h2">
            {sprint.name}
          </Typography>
          {sprintDates(sprint) && (
            <Typography variant="body2" color="text.secondary">
              {sprintDates(sprint)}
            </Typography>
          )}
          {sprint.goal && <Typography sx={{ mt: 0.5 }}>{sprint.goal}</Typography>}
        </Box>
        <Button variant="outlined" onClick={() => setCompleting(true)} disabled={!data}>
          Complete sprint
        </Button>
      </Stack>
      <Stack direction="row" spacing={1.5} sx={{ mb: 2, alignItems: 'center' }}>
        <SearchFilter />
        <AssigneeFilter projectKey={projectKey} />
        <EpicFilter projectKey={projectKey} />
        <FormControlLabel
          label="Only my tickets"
          control={
            <Switch
              checked={assignee === 'me'}
              onChange={(e) => setFilter('assignee', e.target.checked ? ['me'] : [])}
            />
          }
        />
      </Stack>
      {error ? (
        <ErrorAlert error={error} />
      ) : !data ? (
        <LoadingSkeleton rows={5} />
      ) : (
        <>
          {data.items.length === 0 && (
            <Typography color="text.secondary" sx={{ mb: 1 }}>
              This sprint has no tickets yet. Plan tickets into it in the{' '}
              <Link component={RouterLink} to={`/p/${projectKey}/backlog`}>
                backlog
              </Link>
              .
            </Typography>
          )}
          {data.total > data.items.length && (
            <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
              Showing the first {data.items.length} of {data.total} tickets.
            </Typography>
          )}
          <DragDropContext onDragStart={() => setDragging(true)} onDragEnd={drop}>
            <Stack direction="row" spacing={1}>
              {STATUSES.map((status) => (
                <BoardLane key={status} status={status} tickets={lanes[status]} />
              ))}
            </Stack>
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
