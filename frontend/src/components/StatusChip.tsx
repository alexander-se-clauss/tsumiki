import { Chip } from '@mui/material'
import { label, STATUS_COLORS, type Status } from './ticketMeta'

export function StatusChip({ status }: { status: Status }) {
  const { bg, fg } = STATUS_COLORS[status]
  return <Chip label={label(status)} sx={{ bgcolor: bg, color: fg }} />
}
