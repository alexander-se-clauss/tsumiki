import { Alert, AlertTitle, Snackbar } from '@mui/material'
import type { SerializedError } from '@reduxjs/toolkit'
import type { FetchBaseQueryError } from '@reduxjs/toolkit/query'
import { describeError } from '../api/api'

type Props = {
  /** What failed, for example "The ticket could not be moved." */
  message: string
  error: FetchBaseQueryError | SerializedError | undefined
  onClose: () => void
}

/** A non-blocking notice for a failed background action, with the reason from the server. */
export function ErrorSnackbar({ message, error, onClose }: Props) {
  const reason = error && describeError(error)
  return (
    <Snackbar open={Boolean(error)} autoHideDuration={6000} onClose={onClose}>
      <Alert severity="error" onClose={onClose}>
        <AlertTitle>{message}</AlertTitle>
        {reason && (reason.detail ?? reason.title)}
      </Alert>
    </Snackbar>
  )
}
