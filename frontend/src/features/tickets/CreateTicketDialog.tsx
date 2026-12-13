import {
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  MenuItem,
  Stack,
  TextField,
} from '@mui/material'
import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { problemOf, useCreateTicketMutation } from '../../api/api'
import { ErrorAlert } from '../../components/ErrorAlert'
import { MarkdownEditor } from '../../components/MarkdownEditor'
import {
  label,
  PRIORITIES,
  TYPES,
  type Priority,
  type TicketType,
} from '../../components/ticketMeta'
import { UserSelect } from '../../components/UserSelect'
import { EpicSelect } from './EpicSelect'

const DESCRIPTION_TEMPLATES: Record<TicketType, string> = {
  TASK: `## Goal

## Context

## Tasks

## Tests

## Acceptance criteria

## Out of scope`,
  BUG: `## Observed

## Expected

## Steps to reproduce

## Context

## Acceptance criteria`,
  EPIC: '',
}

type Props = {
  projectKey: string
  /** Creates only tickets of this type (the type select is disabled). */
  fixedType?: TicketType
  onClose: () => void
}

export function CreateTicketDialog({ projectKey, fixedType, onClose }: Props) {
  const [type, setType] = useState<TicketType>(fixedType ?? 'TASK')
  const [title, setTitle] = useState('')
  const [description, setDescription] = useState<string | null>(null)
  const template = DESCRIPTION_TEMPLATES[type]
  const [priority, setPriority] = useState<Priority>('MEDIUM')
  const [assigneeId, setAssigneeId] = useState<number | null>(null)
  const [epicKey, setEpicKey] = useState<string | null>(null)
  const [titleMissing, setTitleMissing] = useState(false)
  const [createTicket, { isLoading, error }] = useCreateTicketMutation()
  const navigate = useNavigate()
  const fieldErrors = problemOf(error)?.errors ?? {}

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (!title.trim()) {
      setTitleMissing(true)
      return
    }
    const result = await createTicket({
      key: projectKey,
      createTicketCommand: {
        type,
        title: title.trim(),
        description: description ?? '',
        priority,
        assigneeId: assigneeId ?? undefined,
        epicKey: type === 'EPIC' ? undefined : (epicKey ?? undefined),
      },
    })
    if (result.data) {
      onClose()
      navigate(`/t/${result.data.key}`)
    }
  }

  const titleError = titleMissing ? 'Title is required' : fieldErrors.title
  return (
    <Dialog open onClose={onClose} maxWidth="md" fullWidth>
      <form onSubmit={submit} noValidate>
        <DialogTitle>{fixedType === 'EPIC' ? 'Create epic' : 'Create ticket'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            {error && !Object.keys(fieldErrors).length && <ErrorAlert error={error} />}
            <Stack direction="row" spacing={2}>
              <TextField
                select
                label="Type"
                value={type}
                onChange={(e) => setType(e.target.value as TicketType)}
                disabled={Boolean(fixedType)}
                sx={{ width: 160 }}
              >
                {TYPES.map((t) => (
                  <MenuItem key={t} value={t}>
                    {label(t)}
                  </MenuItem>
                ))}
              </TextField>
              <TextField
                label="Title"
                value={title}
                onChange={(e) => {
                  setTitle(e.target.value)
                  setTitleMissing(false)
                }}
                error={Boolean(titleError)}
                helperText={titleError}
                required
                autoFocus
                fullWidth
              />
            </Stack>
            <MarkdownEditor
              key={type}
              value={description ?? template}
              onChange={(text) => setDescription(text === template ? null : text)}
              placeholder="Description"
            />
            <Stack direction="row" spacing={2}>
              <TextField
                select
                label="Priority"
                value={priority}
                onChange={(e) => setPriority(e.target.value as Priority)}
                fullWidth
              >
                {PRIORITIES.map((p) => (
                  <MenuItem key={p} value={p}>
                    {label(p)}
                  </MenuItem>
                ))}
              </TextField>
              <UserSelect projectKey={projectKey} value={assigneeId} onChange={setAssigneeId} />
              {type !== 'EPIC' && (
                <EpicSelect projectKey={projectKey} value={epicKey} onChange={setEpicKey} />
              )}
            </Stack>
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
