import { Chip } from '@mui/material'
import { label, type Status } from './ticketMeta'

const COLORS: Record<Status, { bg: string; fg: string }> = {
  BACKLOG: { bg: '#f4f4f5', fg: '#52525b' },
  DRAFT: { bg: '#fef9c3', fg: '#854d0e' },
  ANALYSIS: { bg: '#e0f2fe', fg: '#075985' },
  IN_PROGRESS: { bg: '#e0e7ff', fg: '#3730a3' },
  REVIEW: { bg: '#f3e8ff', fg: '#6b21a8' },
  DONE: { bg: '#dcfce7', fg: '#166534' },
}

export function StatusChip({ status }: { status: Status }) {
  const { bg, fg } = COLORS[status]
  return (
    <Chip
      label={label(status)}
      size="small"
      sx={{ bgcolor: bg, color: fg, fontWeight: 500, borderRadius: 1 }}
    />
  )
}
