import { Alert, Box, Button, Paper, Stack, TextField, Typography } from '@mui/material'
import { useState, type FormEvent } from 'react'
import { useLocation, useNavigate, type Location } from 'react-router'
import { useLoginMutation } from '../../api/api'
import { baseApi } from '../../api/baseApi'
import { useAppDispatch } from '../../app/hooks'
import { ErrorAlert } from '../../components/ErrorAlert'
import { Logo } from '../../components/Logo'
import { useDocumentTitle } from '../../components/useDocumentTitle'

type LocationState = { from?: Location } | null

export function LoginPage() {
  useDocumentTitle('Sign in')
  const [login, setLogin] = useState('')
  const [password, setPassword] = useState('')
  const [doLogin, { error, isLoading }] = useLoginMutation()
  const dispatch = useAppDispatch()
  const navigate = useNavigate()
  const from = (useLocation().state as LocationState)?.from ?? '/'

  async function submit(event: FormEvent) {
    event.preventDefault()
    const result = await doLogin({ loginRequest: { login, password } })
    if (!result.error) {
      // Start from a clean cache for the new session.
      dispatch(baseApi.util.resetApiState())
      navigate(from, { replace: true })
    }
  }

  const wrongCredentials = error && 'status' in error && error.status === 401

  return (
    <Box sx={{ minHeight: '100vh', display: 'grid', placeItems: 'center', p: 2 }}>
      <Paper component="form" onSubmit={submit} sx={{ p: 4, width: '100%', maxWidth: 380 }}>
        <Stack spacing={2.5}>
          <Stack spacing={1.5} sx={{ alignItems: 'flex-start', pb: 0.5 }}>
            <Logo size={32} />
            <Typography variant="h1">Sign in to Tsumiki</Typography>
          </Stack>
          {wrongCredentials ? (
            <Alert severity="error">Wrong login or password.</Alert>
          ) : (
            <ErrorAlert error={error} />
          )}
          <TextField
            label="Login"
            value={login}
            onChange={(e) => setLogin(e.target.value)}
            autoComplete="username"
            autoFocus
            required
          />
          <TextField
            label="Password"
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            autoComplete="current-password"
            required
          />
          <Button type="submit" variant="contained" loading={isLoading}>
            Sign in
          </Button>
        </Stack>
      </Paper>
    </Box>
  )
}
