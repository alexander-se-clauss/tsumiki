import { Alert, AlertTitle } from '@mui/material'
import type { SerializedError } from '@reduxjs/toolkit'
import type { FetchBaseQueryError } from '@reduxjs/toolkit/query'
import { problemOf } from '../api/api'

type Props = {
  error: FetchBaseQueryError | SerializedError | undefined
}

/** Shows the problem details of a failed request. */
export function ErrorAlert({ error }: Props) {
  if (!error) {
    return null
  }
  const problem = problemOf(error)
  const title = problem?.title ?? 'Something went wrong'
  const detail = problem?.detail ?? (problem ? undefined : 'The server could not be reached.')
  return (
    <Alert severity="error">
      <AlertTitle>{title}</AlertTitle>
      {detail}
    </Alert>
  )
}
