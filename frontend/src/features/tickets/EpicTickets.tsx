import { Box, List, ListItem, Paper, Typography } from '@mui/material'
import { listPolling, useListTicketsQuery, type TicketDetail } from '../../api/api'
import { EpicProgress } from '../../components/EpicProgress'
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
  return (
    <section>
      <Typography variant="h2" sx={{ mb: 1 }}>
        Tickets
      </Typography>
      <Box sx={{ mb: 1.5 }}>
        <EpicProgress progress={epic.progress} />
      </Box>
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
              <ListItem key={t.key} divider sx={{ gap: 1.5, minHeight: 40 }}>
                <TypeIcon type={t.type} />
                <Box sx={{ width: 72, flexShrink: 0 }}>
                  <TicketKey ticketKey={t.key} />
                </Box>
                <Typography noWrap sx={{ flexGrow: 1 }}>
                  {t.title}
                </Typography>
                <Box sx={{ width: 96, flexShrink: 0, textAlign: 'right' }}>
                  <StatusChip status={t.status} />
                </Box>
                <Box sx={{ width: 140, flexShrink: 0, typography: 'body2' }}>
                  <UserLabel user={t.assignee} />
                </Box>
              </ListItem>
            ))}
          </List>
        </Paper>
      )}
    </section>
  )
}
