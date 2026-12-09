import {
  Button,
  Paper,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material'
import { useState } from 'react'
import { useNavigate } from 'react-router'
import { listPolling, useListEpicsQuery } from '../../api/api'
import { EpicProgress } from '../../components/EpicProgress'
import { ErrorAlert } from '../../components/ErrorAlert'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'
import { PriorityIcon } from '../../components/PriorityIcon'
import { StatusChip } from '../../components/StatusChip'
import { TicketKey } from '../../components/TicketKey'
import { UserLabel } from '../../components/UserLabel'
import { CreateTicketDialog } from '../tickets/CreateTicketDialog'

/** Epics of a project with their progress; a click opens the epic with its tickets. */
export function EpicsTab({ projectKey }: { projectKey: string }) {
  const { data: epics, error } = useListEpicsQuery({ key: projectKey }, listPolling)
  const [creating, setCreating] = useState(false)
  const navigate = useNavigate()

  return (
    <>
      <Stack direction="row" sx={{ justifyContent: 'flex-end', mb: 2 }}>
        <Button variant="outlined" onClick={() => setCreating(true)}>
          Create epic
        </Button>
      </Stack>
      {error ? (
        <ErrorAlert error={error} />
      ) : !epics ? (
        <LoadingSkeleton rows={4} />
      ) : epics.length === 0 ? (
        <Typography color="text.secondary" sx={{ py: 4, textAlign: 'center' }}>
          No epics yet. Epics group related tickets.
        </Typography>
      ) : (
        <TableContainer component={Paper}>
          <Table>
            <TableHead>
              <TableRow>
                <TableCell>Key</TableCell>
                <TableCell sx={{ width: '35%' }}>Title</TableCell>
                <TableCell>Status</TableCell>
                <TableCell>Priority</TableCell>
                <TableCell sx={{ width: '25%' }}>Progress</TableCell>
                <TableCell>Assignee</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {epics.map((epic) => (
                <TableRow
                  key={epic.key}
                  hover
                  onClick={() => navigate(`/t/${epic.key}`)}
                  sx={{ cursor: 'pointer' }}
                >
                  <TableCell>
                    <TicketKey ticketKey={epic.key} />
                  </TableCell>
                  <TableCell>{epic.title}</TableCell>
                  <TableCell>
                    <StatusChip status={epic.status} />
                  </TableCell>
                  <TableCell>
                    <PriorityIcon priority={epic.priority} />
                  </TableCell>
                  <TableCell>
                    <EpicProgress progress={epic.progress} />
                  </TableCell>
                  <TableCell>
                    <UserLabel user={epic.assignee} />
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      )}
      {creating && (
        <CreateTicketDialog
          projectKey={projectKey}
          fixedType="EPIC"
          onClose={() => setCreating(false)}
        />
      )}
    </>
  )
}
