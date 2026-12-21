import {
  Alert,
  Box,
  Button,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogContentText,
  DialogTitle,
  List,
  ListItem,
  Paper,
  Stack,
  TextField,
  Typography,
} from '@mui/material'
import { useState, type FormEvent } from 'react'
import {
  listPolling,
  problemOf,
  sendSecret,
  useDisconnectRepositoryMutation,
  useListRepositoriesQuery,
  useSyncRepositoryMutation,
  type ConnectionView,
  type TestedRepositoryView,
} from '../../api/api'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { ErrorAlert } from '../../components/ErrorAlert'
import { formatDateTime } from '../../components/format'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'
import { RelativeTime } from '../../components/RelativeTime'

type SecretError = NonNullable<Awaited<ReturnType<typeof sendSecret>>['error']>

const STATE_LABELS: Record<ConnectionView['state'], string> = {
  DISCONNECTED: 'Disconnected',
  IMPORTING: 'Importing',
  CONNECTED: 'Connected',
  SYNCING: 'Syncing',
  ERROR: 'Error',
}

const ERROR_TEXTS: Record<NonNullable<ConnectionView['errorCode']>, string> = {
  CREDENTIALS: 'GitHub rejected the token. Replace it.',
  ACCESS: 'The token cannot read this repository or its pull requests.',
  RATE_LIMIT: 'GitHub rate limit reached.',
  NETWORK: 'GitHub was not reachable.',
  UPSTREAM: 'GitHub answered with an error.',
  KEY: 'The stored token cannot be decrypted with the server key. Replace the token.',
  IDENTITY:
    'The repository on GitHub is no longer the connected one. Disconnect, then connect the new one under the same name.',
}

type OpenDialog =
  | { kind: 'connect'; repository?: string }
  | { kind: 'token'; connection: ConnectionView }
  | { kind: 'disconnect'; connection: ConnectionView }

/** Admin only: connected GitHub repositories with their sync status, sync now, connect, replace
 * token, disconnect and reconnect. Tokens are sent with `sendSecret`, never through the store. */
export function GithubRepositories({ projectKey }: { projectKey: string }) {
  const { data, error, refetch } = useListRepositoriesQuery({ key: projectKey }, listPolling)
  const [syncRepository, sync] = useSyncRepositoryMutation()
  const [dialog, setDialog] = useState<OpenDialog | null>(null)
  const close = () => setDialog(null)
  const saved = () => {
    setDialog(null)
    refetch()
  }
  const configured = data?.configured ?? false

  return (
    <section>
      <Typography variant="h2" sx={{ mb: 1 }}>
        GitHub repositories
      </Typography>
      <Typography color="textSecondary" sx={{ mb: 2 }}>
        Tsumiki polls connected repositories and links pull requests to tickets by their key.
      </Typography>
      {error ? (
        <ErrorAlert error={error} />
      ) : !data ? (
        <LoadingSkeleton />
      ) : (
        <Stack spacing={2}>
          <ErrorAlert error={sync.error} />
          {!configured && (
            <Alert severity="warning">
              The server has no GitHub encryption key, so tokens cannot be stored. Set{' '}
              <code>TSUMIKI_GITHUB_ENCRYPTION_KEY</code> and restart Tsumiki to connect
              repositories.
            </Alert>
          )}
          {data.repositories.length === 0 ? (
            <Typography color="textSecondary">No repositories connected.</Typography>
          ) : (
            <Paper>
              <List disablePadding aria-label="GitHub repositories">
                {data.repositories.map((c) => (
                  <ListItem key={c.id} divider sx={{ gap: 2, alignItems: 'flex-start' }}>
                    <ConnectionStatus connection={c} />
                    <Stack direction="row" spacing={1} sx={{ flexShrink: 0 }}>
                      <Button
                        size="small"
                        disabled={!configured || c.state === 'DISCONNECTED' || c.state === 'SYNCING'}
                        loading={sync.isLoading && sync.originalArgs?.id === c.id}
                        onClick={() => syncRepository({ key: projectKey, id: c.id })}
                      >
                        Sync now
                      </Button>
                      {c.state === 'DISCONNECTED' ? (
                        <Button
                          size="small"
                          disabled={!configured}
                          onClick={() => setDialog({ kind: 'connect', repository: c.repository })}
                        >
                          Reconnect
                        </Button>
                      ) : (
                        <>
                          <Button
                            size="small"
                            disabled={!configured}
                            onClick={() => setDialog({ kind: 'token', connection: c })}
                          >
                            Replace token
                          </Button>
                          <Button
                            size="small"
                            color="error"
                            onClick={() => setDialog({ kind: 'disconnect', connection: c })}
                          >
                            Disconnect
                          </Button>
                        </>
                      )}
                    </Stack>
                  </ListItem>
                ))}
              </List>
            </Paper>
          )}
          <Box>
            <Button
              variant="outlined"
              disabled={!configured}
              onClick={() => setDialog({ kind: 'connect' })}
            >
              Connect repository
            </Button>
          </Box>
        </Stack>
      )}
      {dialog?.kind === 'connect' && (
        <ConnectDialog
          projectKey={projectKey}
          repository={dialog.repository}
          onClose={close}
          onSaved={saved}
        />
      )}
      {dialog?.kind === 'token' && (
        <ReplaceTokenDialog
          projectKey={projectKey}
          connection={dialog.connection}
          onClose={close}
          onSaved={saved}
        />
      )}
      {dialog?.kind === 'disconnect' && (
        <DisconnectDialog projectKey={projectKey} connection={dialog.connection} onClose={close} />
      )}
    </section>
  )
}

function ConnectionStatus({ connection: c }: { connection: ConnectionView }) {
  return (
    <Stack spacing={0.5} sx={{ flexGrow: 1, minWidth: 0 }}>
      <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
        <Typography sx={{ fontWeight: 500 }}>{c.repository}</Typography>
        <Chip
          label={STATE_LABELS[c.state]}
          size="small"
          color={c.state === 'ERROR' ? 'error' : 'default'}
        />
      </Stack>
      <Typography variant="body2" color="textSecondary">
        Last success: {c.lastSuccessAt ? <RelativeTime iso={c.lastSuccessAt} /> : 'never'}
        {c.state !== 'DISCONNECTED' && c.nextAttemptAt && (
          <> · Next attempt: {formatDateTime(c.nextAttemptAt)}</>
        )}
      </Typography>
      {c.errorCode && (
        <Typography variant="body2" color="error">
          {ERROR_TEXTS[c.errorCode]}
        </Typography>
      )}
    </Stack>
  )
}

const REPOSITORY_HELP = 'Owner and repository name only, e.g. octo-org/app, not the full URL.'

const TOKEN_HELP =
  'A fine-grained token with read access to the repository metadata and pull requests. ' +
  'Tsumiki stores it encrypted and never shows it again.'

/** Connects a repository, or reconnects a disconnected one (`repository` given). */
function ConnectDialog({
  projectKey,
  repository: initial,
  onClose,
  onSaved,
}: {
  projectKey: string
  repository?: string
  onClose: () => void
  onSaved: () => void
}) {
  const reconnect = initial !== undefined
  const [repository, setRepository] = useState(initial ?? '')
  const [token, setToken] = useState('')
  const [busy, setBusy] = useState<'test' | 'save' | null>(null)
  const [tested, setTested] = useState<string | null>(null)
  const [error, setError] = useState<SecretError>()
  const fieldErrors = problemOf(error)?.errors ?? {}
  const url = `/api/projects/${projectKey}/github/repositories`
  const complete = repository.trim() !== '' && token.trim() !== ''

  function edited() {
    setTested(null)
    setError(undefined)
  }

  async function test() {
    setBusy('test')
    edited()
    const result = await sendSecret<TestedRepositoryView>('POST', `${url}/test`, {
      repository: repository.trim(),
      token: token.trim(),
    })
    setBusy(null)
    if (result.error) {
      setError(result.error)
    } else {
      setTested(result.data.repository)
    }
  }

  async function submit(event: FormEvent) {
    event.preventDefault()
    setBusy('save')
    edited()
    const result = await sendSecret<ConnectionView>('POST', url, {
      repository: repository.trim(),
      token: token.trim(),
    })
    setBusy(null)
    if (result.error) {
      setError(result.error)
    } else {
      onSaved()
    }
  }

  return (
    <Dialog open onClose={onClose} maxWidth="sm" fullWidth>
      <form onSubmit={submit} noValidate>
        <DialogTitle>{reconnect ? `Reconnect ${initial}` : 'Connect repository'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            {reconnect && (
              <DialogContentText>
                Reconnecting imports all pull requests of the repository again, without closing
                tickets. The pull requests kept since the disconnect are updated, not duplicated.
              </DialogContentText>
            )}
            {error && !Object.keys(fieldErrors).length && <ErrorAlert error={error} />}
            {tested && <Alert severity="success">Access to {tested} verified.</Alert>}
            <TextField
              label="Repository"
              placeholder="owner/name"
              value={repository}
              onChange={(e) => {
                setRepository(e.target.value)
                edited()
              }}
              error={Boolean(fieldErrors.repository)}
              helperText={fieldErrors.repository ?? REPOSITORY_HELP}
              slotProps={{ input: { readOnly: reconnect } }}
              autoFocus={!reconnect}
              required
            />
            <TextField
              label="Token"
              type="password"
              autoComplete="new-password"
              value={token}
              onChange={(e) => {
                setToken(e.target.value)
                edited()
              }}
              error={Boolean(fieldErrors.token)}
              helperText={fieldErrors.token ?? TOKEN_HELP}
              autoFocus={reconnect}
              required
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose}>Cancel</Button>
          <Button onClick={test} disabled={!complete || busy !== null} loading={busy === 'test'}>
            Test
          </Button>
          <Button
            type="submit"
            variant="contained"
            disabled={!complete || busy !== null}
            loading={busy === 'save'}
          >
            {reconnect ? 'Reconnect' : 'Connect'}
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}

function ReplaceTokenDialog({
  projectKey,
  connection,
  onClose,
  onSaved,
}: {
  projectKey: string
  connection: ConnectionView
  onClose: () => void
  onSaved: () => void
}) {
  const [token, setToken] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<SecretError>()
  const fieldErrors = problemOf(error)?.errors ?? {}

  async function submit(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError(undefined)
    const result = await sendSecret<ConnectionView>(
      'PUT',
      `/api/projects/${projectKey}/github/repositories/${connection.id}/token`,
      { token: token.trim() },
    )
    setBusy(false)
    if (result.error) {
      setError(result.error)
    } else {
      onSaved()
    }
  }

  return (
    <Dialog open onClose={onClose} maxWidth="sm" fullWidth>
      <form onSubmit={submit} noValidate>
        <DialogTitle>Replace token for {connection.repository}</DialogTitle>
        <DialogContent>
          <Stack spacing={2}>
            <DialogContentText>
              The new token is tested against the repository first. If the test fails, the current
              token stays in use.
            </DialogContentText>
            {error && !Object.keys(fieldErrors).length && <ErrorAlert error={error} />}
            <TextField
              label="New token"
              type="password"
              autoComplete="new-password"
              value={token}
              onChange={(e) => {
                setToken(e.target.value)
                setError(undefined)
              }}
              error={Boolean(fieldErrors.token)}
              helperText={fieldErrors.token ?? TOKEN_HELP}
              autoFocus
              required
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose}>Cancel</Button>
          <Button type="submit" variant="contained" disabled={!token.trim()} loading={busy}>
            Replace
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}

function DisconnectDialog({
  projectKey,
  connection,
  onClose,
}: {
  projectKey: string
  connection: ConnectionView
  onClose: () => void
}) {
  const [disconnect, { isLoading, error }] = useDisconnectRepositoryMutation()

  async function confirm() {
    const result = await disconnect({ key: projectKey, id: connection.id })
    if (!result.error) {
      onClose()
    }
  }

  return (
    <ConfirmDialog
      open
      title={`Disconnect ${connection.repository}?`}
      confirmLabel="Disconnect"
      busy={isLoading}
      onConfirm={confirm}
      onClose={onClose}
    >
      <Stack spacing={2}>
        <ErrorAlert error={error} />
        <DialogContentText>
          Tsumiki stops polling the repository and erases its token. Linked pull requests stay on
          the tickets. You can reconnect later with a new token, which imports the repository again.
        </DialogContentText>
      </Stack>
    </ConfirmDialog>
  )
}
