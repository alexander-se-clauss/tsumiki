import ChecklistOutlined from '@mui/icons-material/ChecklistOutlined'
import { Box, Tooltip } from '@mui/material'
import type { Progress } from '../api/api'

/** Muted "☑ 3/7" for the checklist items of a ticket description; nothing without items. */
export function ChecklistProgress({ checklist }: { checklist: Progress | null }) {
  if (!checklist) {
    return null
  }
  return (
    <Tooltip title={`${checklist.done} of ${checklist.total} checklist items done`}>
      <Box
        component="span"
        sx={{
          display: 'inline-flex',
          alignItems: 'center',
          gap: 0.5,
          flexShrink: 0,
          color: 'text.secondary',
          typography: 'body2',
          fontVariantNumeric: 'tabular-nums',
        }}
      >
        <ChecklistOutlined sx={{ fontSize: 16 }} />
        {checklist.done}/{checklist.total}
      </Box>
    </Tooltip>
  )
}
