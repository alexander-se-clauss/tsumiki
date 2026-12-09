import ContentCopy from '@mui/icons-material/ContentCopy'
import {
  Alert,
  AlertTitle,
  Box,
  Button,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  IconButton,
  InputAdornment,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableRow,
  TextField,
  Tooltip,
  Typography,
} from '@mui/material'
import { useState, type FormEvent } from 'react'
import {
  problemOf,
  useCreateTokenMutation,
  useListTokensQuery,
  useRevokeTokenMutation,
  type TokenView,
  type UserView,
} from '../../api/api'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { ErrorAlert } from '../../components/ErrorAlert'
import { formatDateTime } from '../../components/format'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'

/** API tokens of a user. A new token's secret is shown once, right after creating it; it lives
 * only in this dialog's state and is gone when the dialog closes. */
export function TokensDialog({ user, onClose }: { user: UserView; onClose: () => void }) {
  const { data: tokens, error } = useListTokensQuery({ id: user.id })
  const [secret, setSecret] = useState<string | null>(null)
  const [revoking, setRevoking] = useState<TokenView | null>(null)
  const [revokeToken, revoke] = useRevokeTokenMutation()

  async function confirmRevoke(token: TokenView) {
    const result = await revokeToken({ id: token.id })
    if (!result.error) {
      setRevoking(null)
    }
  }

  return (
    <Dialog open onClose={onClose} maxWidth="md" fullWidth>
      <DialogTitle>API tokens of {user.login}</DialogTitle>
      <DialogContent>
        <Stack spacing={3}>
          {user.type === 'AGENT' && <McpHint />}
          {secret && <NewSecret secret={secret} />}
          <CreateTokenForm userId={user.id} onCreated={setSecret} />
          {error ? (
            <ErrorAlert error={error} />
          ) : !tokens ? (
            <LoadingSkeleton />
          ) : tokens.length === 0 ? (
            <Typography color="text.secondary">No tokens yet.</Typography>
          ) : (
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Name</TableCell>
                  <TableCell>Prefix</TableCell>
                  <TableCell>Created</TableCell>
                  <TableCell>Last used</TableCell>
                  <TableCell />
                </TableRow>
              </TableHead>
              <TableBody>
                {tokens.map((t) => (
                  <TableRow key={t.id}>
                    <TableCell>{t.name}</TableCell>
                    <TableCell sx={{ fontFamily: 'monospace' }}>{t.prefix}…</TableCell>
                    <TableCell>{formatDateTime(t.createdAt)}</TableCell>
                    <TableCell>{t.lastUsedAt ? formatDateTime(t.lastUsedAt) : 'Never'}</TableCell>
                    <TableCell align="right">
                      {t.revoked ? (
                        <Chip label="Revoked" size="small" />
                      ) : (
                        <Button
                          color="error"
                          size="small"
                          aria-label={`Revoke ${t.name}`}
                          onClick={() => {
                            revoke.reset()
                            setRevoking(t)
                          }}
                        >
                          Revoke
                        </Button>
                      )}
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          )}
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Close</Button>
      </DialogActions>
      {revoking && (
        <ConfirmDialog
          open
          title={`Revoke token "${revoking.name}"?`}
          confirmLabel="Revoke"
          busy={revoke.isLoading}
          onConfirm={() => confirmRevoke(revoking)}
          onClose={() => setRevoking(null)}
        >
          <Stack spacing={2}>
            <ErrorAlert error={revoke.error} />
            <Typography>Clients using this token lose access immediately.</Typography>
          </Stack>
        </ConfirmDialog>
      )}
    </Dialog>
  )
}

function CreateTokenForm({
  userId,
  onCreated,
}: {
  userId: number
  onCreated: (secret: string) => void
}) {
  const [name, setName] = useState('')
  const [createToken, { isLoading, error }] = useCreateTokenMutation()
  const fieldError = problemOf(error)?.errors?.name

  async function submit(event: FormEvent) {
    event.preventDefault()
    const result = await createToken({ id: userId, createTokenRequest: { name: name.trim() } })
    if (result.data) {
      onCreated(result.data.token)
      setName('')
    }
  }

  return (
    <Stack spacing={1}>
      {error && !fieldError && <ErrorAlert error={error} />}
      <Stack component="form" onSubmit={submit} noValidate direction="row" spacing={2}>
        <TextField
          label="Token name"
          value={name}
          onChange={(e) => setName(e.target.value)}
          error={Boolean(fieldError)}
          helperText={fieldError ?? 'For example the machine or agent that uses it.'}
          size="small"
          sx={{ flexGrow: 1 }}
          autoFocus
        />
        <Box>
          <Button type="submit" variant="outlined" disabled={!name.trim()} loading={isLoading}>
            Create token
          </Button>
        </Box>
      </Stack>
    </Stack>
  )
}

function NewSecret({ secret }: { secret: string }) {
  const [copied, setCopied] = useState(false)

  async function copy() {
    await navigator.clipboard.writeText(secret)
    setCopied(true)
  }

  return (
    <Alert severity="warning">
      <AlertTitle>Copy the new token now</AlertTitle>
      <Typography sx={{ mb: 1.5 }}>
        This is the only time the token is shown. It cannot be displayed again.
      </Typography>
      <TextField
        label="New token"
        value={secret}
        fullWidth
        size="small"
        slotProps={{
          htmlInput: { readOnly: true, sx: { fontFamily: 'monospace' } },
          input: {
            endAdornment: (
              <InputAdornment position="end">
                <Tooltip title={copied ? 'Copied' : 'Copy'}>
                  <IconButton aria-label="Copy token" onClick={copy} edge="end">
                    <ContentCopy fontSize="small" />
                  </IconButton>
                </Tooltip>
              </InputAdornment>
            ),
          },
        }}
      />
    </Alert>
  )
}

/** How to connect Claude Code with a token of this agent (see docs/agent-guide.md). */
function McpHint() {
  const command =
    `claude mcp add --transport http tsumiki ${window.location.origin}/mcp \\\n` +
    `  --header "Authorization: Bearer tsk_..."`
  return (
    <Alert severity="info">
      <AlertTitle>Connect an agent</AlertTitle>
      Create a token, then register the MCP server in Claude Code with the token in place of{' '}
      <code>tsk_...</code>:
      <Box
        component="pre"
        sx={{ fontFamily: 'monospace', fontSize: '0.8125rem', whiteSpace: 'pre-wrap', mb: 0 }}
      >
        {command}
      </Box>
    </Alert>
  )
}
