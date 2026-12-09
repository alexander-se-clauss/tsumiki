import { Box } from '@mui/material'
import type { EpicRef } from '../api/api'

/** The epic of a ticket as a small label with a flag-coloured dot. */
export function EpicChip({ epic, maxWidth = 180 }: { epic: EpicRef; maxWidth?: number | string }) {
  return (
    <Box
      component="span"
      title={epic.title}
      sx={{
        display: 'inline-flex',
        alignItems: 'center',
        gap: 0.75,
        maxWidth,
        minWidth: 0,
        px: 0.75,
        height: 22,
        borderRadius: 1.5,
        bgcolor: 'grey.100',
        color: 'text.secondary',
        typography: 'caption',
        fontWeight: 500,
        '&::before': {
          content: '""',
          flexShrink: 0,
          width: 6,
          height: 6,
          borderRadius: '2px',
          bgcolor: '#8b6fc0',
        },
      }}
    >
      <Box
        component="span"
        sx={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}
      >
        {epic.title}
      </Box>
    </Box>
  )
}
