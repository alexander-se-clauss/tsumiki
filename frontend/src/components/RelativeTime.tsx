import { Tooltip } from '@mui/material'
import { formatDateTime, formatRelative } from './format'

/** A time relative to now ("5 minutes ago"), with the exact time on hover. */
export function RelativeTime({ iso }: { iso: string }) {
  return (
    <Tooltip title={formatDateTime(iso)}>
      <time dateTime={iso}>{formatRelative(iso)}</time>
    </Tooltip>
  )
}
