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
import { useNavigate } from 'react-router'
import { problemOf, useCreateProjectMutation } from '../../api/api'
import { ErrorAlert } from '../../components/ErrorAlert'

const KEY_PATTERN = /^[A-Z][A-Z0-9]{1,9}$/
const MAX_NAME_LENGTH = 100

type Errors = Partial<Record<'key' | 'name', string>>

function validate(key: string, name: string): Errors {
  const errors: Errors = {}
  if (!KEY_PATTERN.test(key)) {
    errors.key = '2 to 10 characters: an uppercase letter, then uppercase letters or digits.'
  }
  if (!name.trim()) {
    errors.name = 'Required.'
  } else if (name.length > MAX_NAME_LENGTH) {
    errors.name = `At most ${MAX_NAME_LENGTH} characters.`
  }
  return errors
}

type Props = {
  onClose: () => void
}

/** Mounted only while open, so every opening starts with empty fields. */
export function CreateProjectDialog({ onClose }: Props) {
  const [key, setKey] = useState('')
  const [name, setName] = useState('')
  const [description, setDescription] = useState('')
  const [clientErrors, setClientErrors] = useState<Errors>({})
  const [createProject, { error, isLoading }] = useCreateProjectMutation()
  const navigate = useNavigate()

  const problem = problemOf(error)
  const serverErrors: Record<string, string> = {
    ...problem?.errors,
    // A duplicate key belongs to the key field as well.
    ...(problem?.status === 409 && { key: problem.detail ?? 'Key already exists.' }),
  }
  const errors: Record<string, string | undefined> = { ...serverErrors, ...clientErrors }

  async function submit(event: FormEvent) {
    event.preventDefault()
    const invalid = validate(key, name)
    setClientErrors(invalid)
    if (Object.keys(invalid).length > 0) {
      return
    }
    const result = await createProject({
      createProjectCommand: { key, name: name.trim(), description: description.trim() },
    })
    if (result.data) {
      onClose()
      navigate(`/p/${result.data.key}`)
    }
  }

  return (
    <Dialog open onClose={onClose} maxWidth="sm" fullWidth>
      <form onSubmit={submit} noValidate>
        <DialogTitle>Create project</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            {Object.keys(serverErrors).length === 0 && <ErrorAlert error={error} />}
            <TextField
              label="Key"
              value={key}
              onChange={(e) => setKey(e.target.value.toUpperCase())}
              error={Boolean(errors.key)}
              helperText={errors.key ?? 'Prefix of ticket keys, for example APP for APP-42.'}
              required
              autoFocus
            />
            <TextField
              label="Name"
              value={name}
              onChange={(e) => setName(e.target.value)}
              error={Boolean(errors.name)}
              helperText={errors.name}
              required
            />
            <TextField
              label="Description"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              error={Boolean(errors.description)}
              helperText={errors.description}
              multiline
              minRows={3}
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose}>Cancel</Button>
          <Button type="submit" variant="contained" loading={isLoading}>
            Create
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}
