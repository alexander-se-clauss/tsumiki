import { LinearProgress, Stack, Typography } from '@mui/material'
import type { Progress } from '../api/api'

/** Progress bar of an epic with "x of y done". */
export function EpicProgress({ progress }: { progress: Progress | null }) {
  const { done, total } = progress ?? { done: 0, total: 0 }
  return (
    <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center' }}>
      <LinearProgress
        variant="determinate"
        value={total ? (100 * done) / total : 0}
        sx={{
          flexGrow: 1,
          '& .MuiLinearProgress-bar': {
            bgcolor: total > 0 && done === total ? 'success.main' : 'text.primary',
          },
        }}
        aria-label="Progress"
      />
      <Typography
        variant="body2"
        color="text.secondary"
        sx={{ whiteSpace: 'nowrap', fontVariantNumeric: 'tabular-nums' }}
      >
        {done} of {total} done
      </Typography>
    </Stack>
  )
}
