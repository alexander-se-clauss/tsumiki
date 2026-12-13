import {
  Button,
  Paper,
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
import { PageHeader } from '../../components/PageHeader'
import { PriorityIcon } from '../../components/PriorityIcon'
import { StatusChip } from '../../components/StatusChip'
import { TicketKey } from '../../components/TicketKey'
import { isEpicReadyToClose } from '../../components/ticketMeta'
import { UserLabel } from '../../components/UserLabel'
import { CreateTicketDialog } from '../tickets/CreateTicketDialog'

/** Epics of a project with their progress; a click opens the epic with its tickets. */
export function EpicsTab({ projectKey }: { projectKey: string }) {
  const { data: epics, error } = useListEpicsQuery({ key: projectKey }, listPolling)
  const [creating, setCreating] = useState(false)
  const navigate = useNavigate()

  return (
    <>
      <PageHeader
        title="Epics"
        meta={epics && (epics.length === 1 ? '1 epic' : `${epics.length} epics`)}
        actions={
          <Button variant="outlined" onClick={() => setCreating(true)}>
            Create epic
          </Button>
        }
      />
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
                <TableCell sx={{ width: 90 }}>Key</TableCell>
                <TableCell>Title</TableCell>
                <TableCell>Status</TableCell>
                <TableCell>Priority</TableCell>
                <TableCell sx={{ width: 240 }}>Progress</TableCell>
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
                  <TableCell sx={{ fontSize: '0.875rem', fontWeight: 500 }}>{epic.title}</TableCell>
                  <TableCell>
                    <StatusChip status={epic.status} />
                  </TableCell>
                  <TableCell>
                    <PriorityIcon priority={epic.priority} />
                  </TableCell>
                  <TableCell>
                    <EpicProgress progress={epic.progress} />
                    {isEpicReadyToClose(epic) && (
                      <Typography variant="caption" color="text.secondary">
                        All tickets done
                      </Typography>
                    )}
                  </TableCell>
                  <TableCell sx={{ maxWidth: 180 }}>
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
