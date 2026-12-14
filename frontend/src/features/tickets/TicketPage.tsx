import ContentCopy from '@mui/icons-material/ContentCopy'
import DeleteOutlined from '@mui/icons-material/DeleteOutlined'
import {
  Alert,
  Box,
  Button,
  Grid,
  IconButton,
  Stack,
  TextField,
  Tooltip,
  Typography,
} from '@mui/material'
import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router'
import {
  listPolling,
  useDeleteTicketMutation,
  useGetTicketQuery,
  type TicketDetail,
  type UpdateTicketCommand,
} from '../../api/api'
import { ChecklistProgress } from '../../components/ChecklistProgress'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { ErrorAlert } from '../../components/ErrorAlert'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'
import { MarkdownEditor } from '../../components/MarkdownEditor'
import { MarkdownView } from '../../components/MarkdownView'
import { isEpicReadyToClose, projectKeyOf } from '../../components/ticketMeta'
import { TypeIcon } from '../../components/TypeIcon'
import { useDocumentTitle } from '../../components/useDocumentTitle'
import { Comments } from './Comments'
import { EpicTickets } from './EpicTickets'
import { TicketSidebar } from './TicketSidebar'
import { useTicketUpdate } from './useTicketUpdate'

/** Ticket detail. Polls for changes by others; texts being edited live in local state, so a
 * refresh never overwrites them. */
export function TicketPage() {
  const ticketKey = useParams().ticketKey ?? ''
  const projectKey = projectKeyOf(ticketKey)
  const { data: ticket, error, refetch } = useGetTicketQuery({ ticketKey }, listPolling)
  const update = useTicketUpdate(ticket)
  const [deleting, setDeleting] = useState(false)
  const [deleteTicket, deletion] = useDeleteTicketMutation()
  const navigate = useNavigate()
  useDocumentTitle(ticket ? `${ticket.key} ${ticket.title}` : ticketKey)

  if (error) {
    return <ErrorAlert error={error} />
  }
  if (!ticket) {
    return <LoadingSkeleton rows={6} />
  }

  async function confirmDelete() {
    const result = await deleteTicket({ ticketKey })
    if (!result.error) {
      navigate(`/p/${projectKey}/tickets`)
    }
  }

  return (
    <>
      <Stack direction="row" spacing={0.75} sx={{ alignItems: 'center', mb: 0.5 }}>
        <TypeIcon type={ticket.type} />
        <Typography
          variant="body2"
          color="textSecondary"
          sx={{ fontWeight: 500, fontVariantNumeric: 'tabular-nums' }}
        >
          {ticket.key}
        </Typography>
        <CopyKeyButton ticket={ticket} />
        <Box sx={{ flexGrow: 1 }} />
        <ChecklistProgress checklist={ticket.checklist} />
        <Tooltip title="Delete ticket">
          <IconButton aria-label="Delete ticket" onClick={() => setDeleting(true)}>
            <DeleteOutlined fontSize="small" />
          </IconButton>
        </Tooltip>
      </Stack>
      {update.conflict ? (
        <Alert
          severity="warning"
          sx={{ mb: 2 }}
          action={
            <Button
              color="inherit"
              onClick={() => {
                update.reset()
                refetch()
              }}
            >
              Reload
            </Button>
          }
        >
          This ticket was changed by someone else. Reload to see the latest version.
        </Alert>
      ) : (
        update.error && (
          <Box sx={{ mb: 2 }}>
            <ErrorAlert error={update.error} />
          </Box>
        )
      )}
      <Grid container spacing={5}>
        <Grid size={{ xs: 12, md: 8 }}>
          <Stack spacing={4}>
            <EditableTitle ticket={ticket} onSave={update.save} />
            <Description ticket={ticket} onSave={update.save} />
            {isEpicReadyToClose(ticket) && (
              <Alert
                severity="info"
                action={
                  <Button
                    color="inherit"
                    loading={update.saving}
                    onClick={() => update.save({ status: 'DONE' })}
                  >
                    Mark epic done
                  </Button>
                }
              >
                All tickets of this epic are done.
              </Alert>
            )}
            {ticket.type === 'EPIC' && <EpicTickets epic={ticket} projectKey={projectKey} />}
            <Comments ticketKey={ticket.key} />
          </Stack>
        </Grid>
        <Grid size={{ xs: 12, md: 4 }}>
          <TicketSidebar
            ticket={ticket}
            projectKey={projectKey}
            saving={update.saving}
            onSave={update.save}
          />
        </Grid>
      </Grid>
      <ConfirmDialog
        open={deleting}
        title={`Delete ${ticket.key}?`}
        confirmLabel="Delete"
        busy={deletion.isLoading}
        onConfirm={confirmDelete}
        onClose={() => {
          deletion.reset()
          setDeleting(false)
        }}
      >
        <Stack spacing={2}>
          <ErrorAlert error={deletion.error} />
          <Typography>The ticket and its comments are deleted permanently.</Typography>
        </Stack>
      </ConfirmDialog>
    </>
  )
}

const FEEDBACK_MS = 1500

/** Copies `KEY Title`, the start of a commit message. */
function CopyKeyButton({ ticket }: { ticket: TicketDetail }) {
  const [feedback, setFeedback] = useState<string | null>(null)

  useEffect(() => {
    if (!feedback) {
      return
    }
    const timer = window.setTimeout(() => setFeedback(null), FEEDBACK_MS)
    return () => window.clearTimeout(timer)
  }, [feedback])

  async function copy() {
    try {
      // navigator.clipboard is undefined outside a secure context (HTTPS or localhost).
      await navigator.clipboard.writeText(`${ticket.key} ${ticket.title}`)
      setFeedback('Copied')
    } catch {
      setFeedback('Copying needs HTTPS')
    }
  }

  return (
    <Tooltip title={feedback ?? 'Copy key and title'}>
      <IconButton size="small" aria-label="Copy key and title" onClick={copy}>
        <ContentCopy sx={{ fontSize: 14 }} />
      </IconButton>
    </Tooltip>
  )
}

type EditProps = {
  ticket: TicketDetail
  onSave: (command: UpdateTicketCommand) => Promise<boolean>
}

function EditableTitle({ ticket, onSave }: EditProps) {
  const [draft, setDraft] = useState<string | null>(null)

  async function commit() {
    const title = draft?.trim()
    if (!title || title === ticket.title || (await onSave({ title }))) {
      setDraft(null)
    }
  }

  if (draft === null) {
    return (
      <Typography
        variant="h1"
        tabIndex={0}
        role="button"
        aria-label="Edit title"
        onClick={() => setDraft(ticket.title)}
        onKeyDown={(e) => e.key === 'Enter' && setDraft(ticket.title)}
        sx={{
          fontSize: '1.625rem',
          lineHeight: 1.25,
          cursor: 'text',
          borderRadius: 1,
          // A ring instead of padding keeps the title aligned with the text below.
          '&:hover': { bgcolor: 'grey.100', boxShadow: (t) => `0 0 0 6px ${t.palette.grey[100]}` },
        }}
      >
        {ticket.title}
      </Typography>
    )
  }
  return (
    <TextField
      value={draft}
      onChange={(e) => setDraft(e.target.value)}
      onBlur={commit}
      onKeyDown={(e) => {
        // Saving happens on blur only, so Enter cannot save twice with the same version.
        if (e.key === 'Enter') {
          ;(e.target as HTMLInputElement).blur()
        } else if (e.key === 'Escape') {
          setDraft(null)
        }
      }}
      slotProps={{
        htmlInput: {
          'aria-label': 'Title',
          sx: { typography: 'h1', fontSize: '1.625rem', lineHeight: 1.25 },
        },
      }}
      autoFocus
      fullWidth
    />
  )
}

function Description({ ticket, onSave }: EditProps) {
  const [draft, setDraft] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)

  async function save() {
    if (draft === null) {
      return
    }
    setSaving(true)
    const saved = await onSave({ description: draft })
    setSaving(false)
    if (saved) {
      setDraft(null)
    }
  }

  return (
    <section>
      <Stack direction="row" sx={{ alignItems: 'center', justifyContent: 'space-between', mb: 1 }}>
        <Typography variant="h2">Description</Typography>
        {draft === null && <Button onClick={() => setDraft(ticket.description)}>Edit</Button>}
      </Stack>
      {draft !== null ? (
        <>
          <MarkdownEditor value={draft} onChange={setDraft} autoFocus />
          <Stack direction="row" spacing={1} sx={{ mt: 1 }}>
            <Button variant="contained" onClick={save} loading={saving}>
              Save
            </Button>
            <Button onClick={() => setDraft(null)}>Cancel</Button>
          </Stack>
        </>
      ) : ticket.description ? (
        <MarkdownView markdown={ticket.description} />
      ) : (
        <Typography color="textSecondary">No description.</Typography>
      )}
    </section>
  )
}
