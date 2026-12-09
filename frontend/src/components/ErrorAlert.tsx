import { Alert, AlertTitle } from '@mui/material'
import type { SerializedError } from '@reduxjs/toolkit'
import type { FetchBaseQueryError } from '@reduxjs/toolkit/query'
import { describeError } from '../api/api'

type Props = {
  error: FetchBaseQueryError | SerializedError | undefined
}

/** Shows the problem details of a failed request. */
export function ErrorAlert({ error }: Props) {
  if (!error) {
    return null
  }
  const { title, detail } = describeError(error)
  return (
    <Alert severity="error">
      <AlertTitle>{title}</AlertTitle>
      {detail}
    </Alert>
  )
}
