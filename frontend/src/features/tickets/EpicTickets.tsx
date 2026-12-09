import { LinearProgress, List, ListItem, Paper, Stack, Typography } from '@mui/material'
import { listPolling, useListTicketsQuery, type TicketDetail } from '../../api/api'
import { ErrorAlert } from '../../components/ErrorAlert'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'
import { StatusChip } from '../../components/StatusChip'
import { TicketKey } from '../../components/TicketKey'
import { TypeIcon } from '../../components/TypeIcon'
import { UserLabel } from '../../components/UserLabel'

// An epic rarely has more tickets than this; the tickets tab lists all of them anyway.
const MAX_TICKETS = 200

/** Progress and tickets of an epic. */
export function EpicTickets({ epic, projectKey }: { epic: TicketDetail; projectKey: string }) {
  const { data, error } = useListTicketsQuery(
    { key: projectKey, epic: epic.key, size: MAX_TICKETS },
    listPolling,
  )
  const progress = epic.progress ?? { done: 0, total: 0 }
  return (
    <section>
      <Typography variant="h2" sx={{ mb: 1 }}>
        Tickets
      </Typography>
      <Stack direction="row" spacing={2} sx={{ alignItems: 'center', mb: 1.5 }}>
        <LinearProgress
          variant="determinate"
          value={progress.total ? (100 * progress.done) / progress.total : 0}
          sx={{ flexGrow: 1, height: 6, borderRadius: 3 }}
          aria-label="Progress"
        />
        <Typography color="text.secondary" sx={{ whiteSpace: 'nowrap' }}>
          {progress.done} of {progress.total} done
        </Typography>
      </Stack>
      {error ? (
        <ErrorAlert error={error} />
      ) : !data ? (
        <LoadingSkeleton />
      ) : data.items.length === 0 ? (
        <Typography color="text.secondary">No tickets in this epic yet.</Typography>
      ) : (
        <Paper>
          <List dense disablePadding>
            {data.items.map((t) => (
              <ListItem key={t.key} divider sx={{ gap: 1.5 }}>
                <TypeIcon type={t.type} />
                <TicketKey ticketKey={t.key} />
                <Typography sx={{ flexGrow: 1 }}>{t.title}</Typography>
                <StatusChip status={t.status} />
                <UserLabel user={t.assignee} />
              </ListItem>
            ))}
          </List>
        </Paper>
      )}
    </section>
  )
}
