import { Typography } from '@mui/material'
import type { EpicRef } from '../api/api'

/** The epic of a ticket as a small coloured label. */
export function EpicChip({ epic, maxWidth = 180 }: { epic: EpicRef; maxWidth?: number | string }) {
  return (
    <Typography
      variant="body2"
      noWrap
      sx={{ px: 1, borderRadius: 1, bgcolor: '#ede9fe', color: '#5b21b6', maxWidth }}
    >
      {epic.title}
    </Typography>
  )
}
