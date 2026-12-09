import {
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Stack,
  TextField,
} from '@mui/material'
import { useState, type FormEvent } from 'react'
import {
  problemOf,
  useCreateSprintMutation,
  useUpdateSprintMutation,
  type SprintView,
} from '../../api/api'
import { ErrorAlert } from '../../components/ErrorAlert'

const MAX_NAME_LENGTH = 100

type Props = {
  projectKey: string
  /** The sprint to edit; without one a new sprint is created with `defaultName`. */
  sprint?: SprintView
  defaultName?: string
  onClose: () => void
}

/** Create or edit a sprint. Mounted only while open, so every opening starts fresh. */
export function SprintDialog({ projectKey, sprint, defaultName = '', onClose }: Props) {
  const [name, setName] = useState(sprint?.name ?? defaultName)
  const [goal, setGoal] = useState(sprint?.goal ?? '')
  const [startDate, setStartDate] = useState(sprint?.startDate ?? '')
  const [endDate, setEndDate] = useState(sprint?.endDate ?? '')
  const [clientErrors, setClientErrors] = useState<Record<string, string>>({})
  const [createSprint, created] = useCreateSprintMutation()
  const [updateSprint, updated] = useUpdateSprintMutation()
  const error = sprint ? updated.error : created.error
  const serverErrors = problemOf(error)?.errors ?? {}
  const errors: Record<string, string | undefined> = { ...serverErrors, ...clientErrors }

  async function submit(event: FormEvent) {
    event.preventDefault()
    const invalid: Record<string, string> = {}
    if (!name.trim()) {
      invalid.name = 'Required.'
    } else if (name.length > MAX_NAME_LENGTH) {
      invalid.name = `At most ${MAX_NAME_LENGTH} characters.`
    }
    if (startDate && endDate && endDate < startDate) {
      invalid.endDate = 'Must not be before the start date.'
    }
    setClientErrors(invalid)
    if (Object.keys(invalid).length > 0) {
      return
    }
    const fields = { name: name.trim(), goal: goal.trim() }
    const result = sprint
      ? await updateSprint({
          id: sprint.id,
          // null clears a date
          updateSprintCommand: {
            ...fields,
            startDate: startDate || null,
            endDate: endDate || null,
          },
        })
      : await createSprint({
          key: projectKey,
          createSprintCommand: {
            ...fields,
            startDate: startDate || undefined,
            endDate: endDate || undefined,
          },
        })
    if (!result.error) {
      onClose()
    }
  }

  return (
    <Dialog open onClose={onClose} maxWidth="sm" fullWidth>
      <form onSubmit={submit} noValidate>
        <DialogTitle>{sprint ? 'Edit sprint' : 'Create sprint'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            {Object.keys(serverErrors).length === 0 && <ErrorAlert error={error} />}
            <TextField
              label="Name"
              value={name}
              onChange={(e) => setName(e.target.value)}
              error={Boolean(errors.name)}
              helperText={errors.name}
              required
              autoFocus
            />
            <TextField
              label="Goal"
              value={goal}
              onChange={(e) => setGoal(e.target.value)}
              multiline
              minRows={2}
            />
            <Stack direction="row" spacing={2}>
              <TextField
                label="Start date"
                type="date"
                value={startDate}
                onChange={(e) => setStartDate(e.target.value)}
                error={Boolean(errors.startDate)}
                helperText={errors.startDate}
                slotProps={{ inputLabel: { shrink: true } }}
                fullWidth
              />
              <TextField
                label="End date"
                type="date"
                value={endDate}
                onChange={(e) => setEndDate(e.target.value)}
                error={Boolean(errors.endDate)}
                helperText={errors.endDate}
                slotProps={{ inputLabel: { shrink: true } }}
                fullWidth
              />
            </Stack>
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose}>Cancel</Button>
          <Button
            type="submit"
            variant="contained"
            loading={created.isLoading || updated.isLoading}
          >
            {sprint ? 'Save' : 'Create'}
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}
