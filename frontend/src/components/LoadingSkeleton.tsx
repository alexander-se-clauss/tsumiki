import { Skeleton, Stack } from '@mui/material'

type Props = {
  rows?: number
}

/** Placeholder rows while a list or page is loading. */
export function LoadingSkeleton({ rows = 3 }: Props) {
  return (
    <Stack spacing={1} aria-busy="true" aria-label="Loading">
      {Array.from({ length: rows }, (_, i) => (
        <Skeleton key={i} variant="rounded" height={40} />
      ))}
    </Stack>
  )
}
