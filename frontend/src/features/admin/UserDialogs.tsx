import {
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControlLabel,
  MenuItem,
  Stack,
  Switch,
  TextField,
} from '@mui/material'
import { useState, type FormEvent } from 'react'
import {
  problemOf,
  useCreateUserMutation,
  useUpdateUserMutation,
  type UserView,
} from '../../api/api'
import { ErrorAlert } from '../../components/ErrorAlert'
import { MIN_PASSWORD_LENGTH } from '../auth/ChangePasswordDialog'

type UserType = UserView['type']

const passwordHint = `At least ${MIN_PASSWORD_LENGTH} characters.`

/** Creates a human (with password) or an agent (without, it logs in with API tokens). */
export function CreateUserDialog({ onClose }: { onClose: () => void }) {
  const [type, setType] = useState<UserType>('HUMAN')
  const [login, setLogin] = useState('')
  const [name, setName] = useState('')
  const [password, setPassword] = useState('')
  const [submitted, setSubmitted] = useState(false)
  const [createUser, { isLoading, error }] = useCreateUserMutation()
  const fieldErrors = problemOf(error)?.errors ?? {}

  const human = type === 'HUMAN'
  const loginError = submitted && !login.trim() ? 'Login is required' : fieldErrors.login
  const nameError = submitted && !name.trim() ? 'Name is required' : fieldErrors.name
  const passwordError =
    submitted && human && password.length < MIN_PASSWORD_LENGTH
      ? passwordHint
      : fieldErrors.password

  async function submit(event: FormEvent) {
    event.preventDefault()
    setSubmitted(true)
    if (!login.trim() || !name.trim() || (human && password.length < MIN_PASSWORD_LENGTH)) {
      return
    }
    const result = await createUser({
      createUserCommand: {
        type,
        login: login.trim(),
        name: name.trim(),
        password: human ? password : undefined,
      },
    })
    if (!result.error) {
      onClose()
    }
  }

  return (
    <Dialog open onClose={onClose} maxWidth="xs" fullWidth>
      <form onSubmit={submit} noValidate>
        <DialogTitle>Create user</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            {error && !Object.keys(fieldErrors).length && <ErrorAlert error={error} />}
            <TextField
              select
              label="Type"
              value={type}
              onChange={(e) => setType(e.target.value as UserType)}
              helperText={human ? undefined : 'Agents sign in with API tokens only.'}
            >
              <MenuItem value="HUMAN">Human</MenuItem>
              <MenuItem value="AGENT">Agent</MenuItem>
            </TextField>
            <TextField
              label="Login"
              value={login}
              onChange={(e) => setLogin(e.target.value)}
              error={Boolean(loginError)}
              helperText={loginError}
              required
              autoFocus
            />
            <TextField
              label="Name"
              value={name}
              onChange={(e) => setName(e.target.value)}
              error={Boolean(nameError)}
              helperText={nameError}
              required
            />
            {human && (
              <TextField
                label="Password"
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                autoComplete="new-password"
                error={Boolean(passwordError)}
                helperText={passwordError ?? passwordHint}
                required
              />
            )}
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

/** Edits name and active flag; for humans also the admin flag and a password reset. */
export function EditUserDialog({ user, onClose }: { user: UserView; onClose: () => void }) {
  const [name, setName] = useState(user.name)
  const [active, setActive] = useState(user.active)
  const [admin, setAdmin] = useState(user.admin)
  const [password, setPassword] = useState('')
  const [submitted, setSubmitted] = useState(false)
  const [updateUser, { isLoading, error }] = useUpdateUserMutation()
  const fieldErrors = problemOf(error)?.errors ?? {}

  const human = user.type === 'HUMAN'
  const nameError = submitted && !name.trim() ? 'Name is required' : fieldErrors.name
  const passwordError =
    submitted && password && password.length < MIN_PASSWORD_LENGTH
      ? passwordHint
      : fieldErrors.password

  async function submit(event: FormEvent) {
    event.preventDefault()
    setSubmitted(true)
    if (!name.trim() || (password && password.length < MIN_PASSWORD_LENGTH)) {
      return
    }
    const result = await updateUser({
      id: user.id,
      updateUserCommand: {
        name: name.trim(),
        active,
        admin: human ? admin : undefined,
        password: password || undefined,
      },
    })
    if (!result.error) {
      onClose()
    }
  }

  return (
    <Dialog open onClose={onClose} maxWidth="xs" fullWidth>
      <form onSubmit={submit} noValidate>
        <DialogTitle>Edit {user.login}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            {error && !Object.keys(fieldErrors).length && <ErrorAlert error={error} />}
            <TextField
              label="Name"
              value={name}
              onChange={(e) => setName(e.target.value)}
              error={Boolean(nameError)}
              helperText={nameError}
              required
              autoFocus
            />
            <FormControlLabel
              control={<Switch checked={active} onChange={(e) => setActive(e.target.checked)} />}
              label="Active"
            />
            {human && (
              <>
                <FormControlLabel
                  control={<Switch checked={admin} onChange={(e) => setAdmin(e.target.checked)} />}
                  label="Admin"
                />
                <TextField
                  label="New password"
                  type="password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  autoComplete="new-password"
                  error={Boolean(passwordError)}
                  helperText={passwordError ?? 'Leave empty to keep the current password.'}
                />
              </>
            )}
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose}>Cancel</Button>
          <Button type="submit" variant="contained" loading={isLoading}>
            Save
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}
