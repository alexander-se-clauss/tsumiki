import { LinearProgress, Stack, Typography } from '@mui/material'
import type { Progress } from '../api/api'

/** Progress bar of an epic with "x of y done". */
export function EpicProgress({ progress }: { progress: Progress | null }) {
  const { done, total } = progress ?? { done: 0, total: 0 }
  return (
    <Stack direction="row" spacing={2} sx={{ alignItems: 'center' }}>
      <LinearProgress
        variant="determinate"
        value={total ? (100 * done) / total : 0}
        sx={{ flexGrow: 1, height: 6, borderRadius: 3 }}
        aria-label="Progress"
      />
      <Typography color="text.secondary" sx={{ whiteSpace: 'nowrap' }}>
        {done} of {total} done
      </Typography>
    </Stack>
  )
}
