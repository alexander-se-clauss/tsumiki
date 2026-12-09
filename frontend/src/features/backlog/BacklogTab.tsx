import { DragDropContext, type DropResult } from '@hello-pangea/dnd'
import { Button, FormControlLabel, Switch, Typography } from '@mui/material'
import type { SerializedError } from '@reduxjs/toolkit'
import type { FetchBaseQueryError } from '@reduxjs/toolkit/query'
import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { generatedApi, listPolling, useListSprintsQuery, useMeQuery } from '../../api/api'
import { useAppStore } from '../../app/hooks'
import { ErrorAlert } from '../../components/ErrorAlert'
import { ErrorSnackbar } from '../../components/ErrorSnackbar'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'
import { PageHeader } from '../../components/PageHeader'
import { AssigneeFilter, EpicFilter, SearchFilter } from '../tickets/TicketFilters'
import { useSetFilter } from '../tickets/useSetFilter'
import { BacklogSection } from './BacklogSection'
import {
  afterKeyFor,
  sectionQuery,
  sprintIdOf,
  visibleTickets,
  type BacklogFilters,
} from './planning'
import { SprintDialog } from './SprintDialog'
import { useMoveTicket } from './useMoveTicket'

/** Sprint planning: the active sprint, the planned sprints and the backlog as sections. */
export function BacklogTab({ projectKey }: { projectKey: string }) {
  const [params] = useSearchParams()
  const setFilter = useSetFilter()
  const store = useAppStore()
  const { data: me } = useMeQuery()
  const { data: sprints, error } = useListSprintsQuery({ key: projectKey }, listPolling)
  const move = useMoveTicket(projectKey)
  const [dragging, setDragging] = useState(false)
  const [moveError, setMoveError] = useState<FetchBaseQueryError | SerializedError>()
  const [creating, setCreating] = useState(false)

  const assignee = params.get('assignee') ?? ''
  const filters: BacklogFilters = {
    q: params.get('q') ?? '',
    assignee: assignee === 'me' ? String(me?.id) : assignee,
    epic: params.get('epic') ?? '',
    hideDone: params.get('showDone') !== '1',
  }
  const openSprints = sprints?.filter((s) => s.state !== 'CLOSED') ?? []
  const plannedSprints = openSprints.filter((s) => s.state === 'PLANNED')

  async function drop({ draggableId, source, destination }: DropResult) {
    setDragging(false)
    if (
      !destination ||
      (destination.droppableId === source.droppableId && destination.index === source.index)
    ) {
      return
    }
    const toSprintId = sprintIdOf(destination.droppableId)
    const target = generatedApi.endpoints.listTickets.select(sectionQuery(projectKey, toSprintId))(
      store.getState(),
    ).data
    const visibleTarget = target ? visibleTickets(target.items, filters) : []
    setMoveError(
      await move({
        ticketKey: draggableId,
        fromSprintId: sprintIdOf(source.droppableId),
        toSprintId,
        afterKey: afterKeyFor(visibleTarget, draggableId, destination.index),
      }),
    )
  }

  return (
    <>
      <PageHeader
        actions={
          <Button variant="outlined" onClick={() => setCreating(true)} disabled={!sprints}>
            Create sprint
          </Button>
        }
      >
        <SearchFilter />
        <AssigneeFilter projectKey={projectKey} />
        <EpicFilter projectKey={projectKey} />
        <FormControlLabel
          label="Hide done"
          sx={{ mx: 0.5, '& .MuiFormControlLabel-label': { typography: 'body2' } }}
          control={
            <Switch
              size="small"
              checked={filters.hideDone}
              onChange={(e) => setFilter('showDone', e.target.checked ? [] : ['1'])}
            />
          }
        />
      </PageHeader>
      {error ? (
        <ErrorAlert error={error} />
      ) : !sprints ? (
        <LoadingSkeleton rows={5} />
      ) : (
        <DragDropContext onDragStart={() => setDragging(true)} onDragEnd={drop}>
          {openSprints.length === 0 && (
            <Typography color="text.secondary" sx={{ mb: 2 }}>
              No open sprints. Create a sprint to plan work from the backlog.
            </Typography>
          )}
          {[...openSprints, null].map((sprint) => (
            <BacklogSection
              key={sprint?.id ?? 'backlog'}
              projectKey={projectKey}
              sprint={sprint}
              plannedSprints={plannedSprints}
              filters={filters}
              polling={!dragging}
            />
          ))}
        </DragDropContext>
      )}
      {creating && sprints && (
        <SprintDialog
          projectKey={projectKey}
          defaultName={nextSprintName(sprints.map((s) => s.name))}
          onClose={() => setCreating(false)}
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

/** "Sprint N" after the highest number used so far. */
function nextSprintName(names: string[]): string {
  const numbers = names.map((name) => /^Sprint (\d+)$/.exec(name)?.[1]).map(Number)
  return `Sprint ${Math.max(0, ...numbers.filter(Number.isFinite)) + 1}`
}
