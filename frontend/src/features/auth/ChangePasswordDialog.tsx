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
import { problemOf, useChangePasswordMutation } from '../../api/api'
import { ErrorAlert } from '../../components/ErrorAlert'

export const MIN_PASSWORD_LENGTH = 8

type Props = {
  onClose: () => void
}

/** Mounted only while open, so every opening starts with empty fields. */
export function ChangePasswordDialog({ onClose }: Props) {
  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [tooShort, setTooShort] = useState(false)
  const [changePassword, { error, isLoading }] = useChangePasswordMutation()
  const fieldErrors = problemOf(error)?.errors ?? {}

  async function submit(event: FormEvent) {
    event.preventDefault()
    const short = newPassword.length < MIN_PASSWORD_LENGTH
    setTooShort(short)
    if (short) {
      return
    }
    const result = await changePassword({ changePasswordRequest: { currentPassword, newPassword } })
    if (!result.error) {
      onClose()
    }
  }

  const newPasswordError = tooShort
    ? `At least ${MIN_PASSWORD_LENGTH} characters.`
    : fieldErrors.newPassword

  return (
    <Dialog open onClose={onClose} maxWidth="xs" fullWidth>
      <form onSubmit={submit}>
        <DialogTitle>Change password</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            {!fieldErrors.currentPassword && !fieldErrors.newPassword && (
              <ErrorAlert error={error} />
            )}
            <TextField
              label="Current password"
              type="password"
              value={currentPassword}
              onChange={(e) => setCurrentPassword(e.target.value)}
              autoComplete="current-password"
              error={Boolean(fieldErrors.currentPassword)}
              helperText={fieldErrors.currentPassword}
              required
              autoFocus
            />
            <TextField
              label="New password"
              type="password"
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
              autoComplete="new-password"
              error={Boolean(newPasswordError)}
              helperText={newPasswordError}
              required
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose}>Cancel</Button>
          <Button type="submit" variant="contained" loading={isLoading}>
            Change password
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}
