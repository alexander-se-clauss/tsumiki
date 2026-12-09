import {
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  MenuItem,
  Stack,
  TextField,
  Typography,
} from '@mui/material'
import { useState, type FormEvent } from 'react'
import { useCompleteSprintMutation, type SprintView } from '../../api/api'
import { ErrorAlert } from '../../components/ErrorAlert'

const BACKLOG = 'BACKLOG'

type Props = {
  sprint: SprintView
  /** Tickets of the sprint whose status is not `DONE`. */
  openCount: number
  /** Planned sprints in API order (by start date); the first one is the default target. */
  plannedSprints: SprintView[]
  onClose: () => void
}

export function CompleteSprintDialog({ sprint, openCount, plannedSprints, onClose }: Props) {
  const [target, setTarget] = useState(
    plannedSprints.length > 0 ? String(plannedSprints[0].id) : BACKLOG,
  )
  const [completeSprint, { isLoading, error }] = useCompleteSprintMutation()

  async function complete(event: FormEvent) {
    event.preventDefault()
    const result = await completeSprint({
      id: sprint.id,
      completeSprintCommand: { moveOpenTo: openCount > 0 ? target : BACKLOG },
    })
    if (!result.error) {
      onClose()
    }
  }

  return (
    <Dialog open onClose={onClose} maxWidth="xs" fullWidth>
      <form onSubmit={complete}>
        <DialogTitle>Complete {sprint.name}</DialogTitle>
        <DialogContent>
          <Stack spacing={2}>
            <ErrorAlert error={error} />
            {openCount === 0 ? (
              <Typography>All tickets of this sprint are done.</Typography>
            ) : (
              <>
                <Typography>
                  {openCount === 1 ? '1 ticket is' : `${openCount} tickets are`} not done. Done
                  tickets stay in the closed sprint.
                </Typography>
                <TextField
                  select
                  label="Move open tickets to"
                  value={target}
                  onChange={(e) => setTarget(e.target.value)}
                >
                  <MenuItem value={BACKLOG}>Backlog</MenuItem>
                  {plannedSprints.map((s) => (
                    <MenuItem key={s.id} value={String(s.id)}>
                      {s.name}
                    </MenuItem>
                  ))}
                </TextField>
              </>
            )}
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose}>Cancel</Button>
          <Button type="submit" variant="contained" loading={isLoading} autoFocus>
            Complete sprint
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}
