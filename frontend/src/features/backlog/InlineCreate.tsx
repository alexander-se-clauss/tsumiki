import { TextField } from '@mui/material'
import { useState, type FormEvent } from 'react'
import { problemOf, useCreateTicketMutation } from '../../api/api'

type Props = {
  projectKey: string
  /** The sprint to create in, or `null` for the backlog. */
  sprintId: number | null
}

/** Title-only ticket creation at the end of a section: Enter creates a task and clears the field. */
export function InlineCreate({ projectKey, sprintId }: Props) {
  const [title, setTitle] = useState('')
  const [createTicket, { isLoading, error, reset }] = useCreateTicketMutation()
  const problem = problemOf(error)
  const errorText = error && (problem?.errors?.title ?? problem?.title ?? 'Could not create.')

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (!title.trim() || isLoading) {
      return
    }
    const result = await createTicket({
      key: projectKey,
      createTicketCommand: { type: 'TASK', title: title.trim(), sprintId: sprintId ?? undefined },
    })
    if (!result.error) {
      setTitle('')
    }
  }

  return (
    <form onSubmit={submit} noValidate>
      <TextField
        placeholder="+ Create task"
        value={title}
        onChange={(e) => {
          setTitle(e.target.value)
          reset()
        }}
        error={Boolean(errorText)}
        helperText={errorText}
        slotProps={{
          htmlInput: { 'aria-label': 'New task title' },
          input: { disableUnderline: true },
        }}
        variant="standard"
        size="small"
        fullWidth
        sx={{ px: 2, py: 0.75, '& .MuiInputBase-root:focus-within': { color: 'text.primary' } }}
      />
    </form>
  )
}
