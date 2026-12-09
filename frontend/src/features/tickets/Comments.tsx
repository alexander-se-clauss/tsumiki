import DeleteOutlined from '@mui/icons-material/DeleteOutlined'
import EditOutlined from '@mui/icons-material/EditOutlined'
import { Box, Button, IconButton, Paper, Stack, Tooltip, Typography } from '@mui/material'
import { useState } from 'react'
import {
  listPolling,
  useAddCommentMutation,
  useDeleteCommentMutation,
  useListCommentsQuery,
  useMeQuery,
  useUpdateCommentMutation,
  type CommentView,
} from '../../api/api'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { ErrorAlert } from '../../components/ErrorAlert'
import { formatDateTime } from '../../components/format'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'
import { MarkdownEditor } from '../../components/MarkdownEditor'
import { MarkdownView } from '../../components/MarkdownView'
import { label, PRIORITIES, STATUSES, TYPES } from '../../components/ticketMeta'
import { UserAvatar, UserLabel } from '../../components/UserLabel'

/** Comments of a ticket, oldest first, with an add box at the end. */
export function Comments({ ticketKey }: { ticketKey: string }) {
  const { data: comments, error } = useListCommentsQuery({ ticketKey }, listPolling)
  return (
    <section>
      <Typography variant="h2" sx={{ mb: 1.5 }}>
        Comments
      </Typography>
      {error ? (
        <ErrorAlert error={error} />
      ) : !comments ? (
        <LoadingSkeleton />
      ) : (
        <Stack spacing={1.5}>
          {comments.length === 0 && (
            <Typography color="text.secondary">No comments yet.</Typography>
          )}
          {comments.map((c) =>
            c.kind === 'SYSTEM' ? (
              <SystemComment key={c.id} comment={c} />
            ) : (
              <UserComment key={c.id} comment={c} />
            ),
          )}
          <AddComment ticketKey={ticketKey} />
        </Stack>
      )}
    </section>
  )
}

const ENUMS: string[] = [...STATUSES, ...PRIORITIES, ...TYPES]

/** A change logged by the server, e.g. "Status: BACKLOG → REVIEW", with readable enum values. */
function SystemComment({ comment }: { comment: CommentView }) {
  const body = comment.body.replace(/\b[A-Z][A-Z_]+\b/g, (word) =>
    ENUMS.includes(word) ? label(word) : word,
  )
  return (
    <Stack direction="row" spacing={1} sx={{ alignItems: 'center', px: 1.5 }}>
      <UserAvatar user={comment.author} size={20} />
      <Typography variant="body2" color="text.secondary">
        <Box component="span" sx={{ color: 'text.primary', fontWeight: 500 }}>
          {comment.author.name}
        </Box>{' '}
        · {body} · {formatDateTime(comment.createdAt)}
      </Typography>
    </Stack>
  )
}

function UserComment({ comment }: { comment: CommentView }) {
  const { data: me } = useMeQuery()
  const [draft, setDraft] = useState<string | null>(null)
  const [deleting, setDeleting] = useState(false)
  const [updateComment, update] = useUpdateCommentMutation()
  const [deleteComment, remove] = useDeleteCommentMutation()
  const own = me?.id === comment.author.id

  async function save() {
    if (!draft?.trim()) {
      return
    }
    const result = await updateComment({ id: comment.id, commentCommand: { body: draft } })
    if (!result.error) {
      setDraft(null)
    }
  }

  return (
    <Paper sx={{ p: 1.5, px: 2 }}>
      <Stack direction="row" spacing={1} sx={{ alignItems: 'center', mb: 0.5 }}>
        <UserLabel user={comment.author} />
        <Typography variant="body2" color="text.secondary" sx={{ flexGrow: 1 }}>
          {formatDateTime(comment.createdAt)}
          {comment.updatedAt !== comment.createdAt && ' (edited)'}
        </Typography>
        {own && draft === null && (
          <Tooltip title="Edit">
            <IconButton
              size="small"
              aria-label="Edit comment"
              onClick={() => setDraft(comment.body)}
            >
              <EditOutlined fontSize="small" />
            </IconButton>
          </Tooltip>
        )}
        {(own || me?.admin) && (
          <Tooltip title="Delete">
            <IconButton size="small" aria-label="Delete comment" onClick={() => setDeleting(true)}>
              <DeleteOutlined fontSize="small" />
            </IconButton>
          </Tooltip>
        )}
      </Stack>
      {draft === null ? (
        <MarkdownView markdown={comment.body} />
      ) : (
        <>
          {update.error && <ErrorAlert error={update.error} />}
          <MarkdownEditor value={draft} onChange={setDraft} compact autoFocus />
          <Stack direction="row" spacing={1} sx={{ mt: 1 }}>
            <Button
              variant="contained"
              onClick={save}
              loading={update.isLoading}
              disabled={!draft.trim()}
            >
              Save
            </Button>
            <Button onClick={() => setDraft(null)}>Cancel</Button>
          </Stack>
        </>
      )}
      <ConfirmDialog
        open={deleting}
        title="Delete comment?"
        confirmLabel="Delete"
        busy={remove.isLoading}
        onConfirm={async () => {
          const result = await deleteComment({ id: comment.id })
          if (!result.error) {
            setDeleting(false)
          }
        }}
        onClose={() => setDeleting(false)}
      >
        {remove.error ? (
          <ErrorAlert error={remove.error} />
        ) : (
          'This comment is deleted permanently.'
        )}
      </ConfirmDialog>
    </Paper>
  )
}

function AddComment({ ticketKey }: { ticketKey: string }) {
  const [body, setBody] = useState('')
  // The editor only reads its value on mount: a new key clears it after posting.
  const [editorKey, setEditorKey] = useState(0)
  const [addComment, { isLoading, error }] = useAddCommentMutation()

  async function submit() {
    const result = await addComment({ ticketKey, commentCommand: { body } })
    if (!result.error) {
      setBody('')
      setEditorKey((k) => k + 1)
    }
  }

  return (
    <Box>
      {error && <ErrorAlert error={error} />}
      <MarkdownEditor
        key={editorKey}
        value=""
        onChange={setBody}
        compact
        placeholder="Add a comment"
      />
      <Button
        variant="contained"
        onClick={submit}
        loading={isLoading}
        disabled={!body.trim()}
        sx={{ mt: 1 }}
      >
        Comment
      </Button>
    </Box>
  )
}
