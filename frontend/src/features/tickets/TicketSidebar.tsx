import { Box, Divider, Link, MenuItem, Paper, Stack, TextField, Typography } from '@mui/material'
import type { ReactNode } from 'react'
import { useListSprintsQuery, type TicketDetail, type UpdateTicketCommand } from '../../api/api'
import { PriorityIcon } from '../../components/PriorityIcon'
import { RelativeTime } from '../../components/RelativeTime'
import { StatusChip } from '../../components/StatusChip'
import {
  label,
  PRIORITIES,
  STATUSES,
  type Priority,
  type Status,
} from '../../components/ticketMeta'
import { UserLabel } from '../../components/UserLabel'
import { UserSelect } from '../../components/UserSelect'
import { EpicSelect } from './EpicSelect'

type Props = {
  ticket: TicketDetail
  projectKey: string
  saving: boolean
  onSave: (command: UpdateTicketCommand) => void
}

/** Fields of a ticket; every change saves immediately. */
export function TicketSidebar({ ticket, projectKey, saving, onSave }: Props) {
  const isEpic = ticket.type === 'EPIC'
  return (
    // The fields read as plain values; their outline only appears on hover and focus.
    <Paper
      sx={{
        p: 1.5,
        position: 'sticky',
        top: 0,
        bgcolor: 'grey.50',
        borderColor: 'grey.100',
        '& .MuiOutlinedInput-root': { bgcolor: 'transparent' },
        '& .MuiOutlinedInput-root:not(:hover):not(.Mui-focused) .MuiOutlinedInput-notchedOutline': {
          borderColor: 'transparent',
        },
        '& .MuiOutlinedInput-root:hover': { bgcolor: 'background.paper' },
      }}
    >
      <Stack spacing={1.5}>
        <TextField
          select
          label="Status"
          value={ticket.status}
          disabled={saving}
          onChange={(e) => onSave({ status: e.target.value as Status })}
          slotProps={{ select: { renderValue: (s) => <StatusChip status={s as Status} /> } }}
          fullWidth
        >
          {STATUSES.map((s) => (
            <MenuItem key={s} value={s}>
              {label(s)}
            </MenuItem>
          ))}
        </TextField>
        <TextField
          select
          label="Priority"
          value={ticket.priority}
          disabled={saving}
          onChange={(e) => onSave({ priority: e.target.value as Priority })}
          fullWidth
        >
          {PRIORITIES.map((p) => (
            <MenuItem key={p} value={p}>
              <PriorityIcon priority={p} />
              <Typography component="span" sx={{ ml: 1 }}>
                {label(p)}
              </Typography>
            </MenuItem>
          ))}
        </TextField>
        <UserSelect
          projectKey={projectKey}
          value={ticket.assignee?.id ?? null}
          disabled={saving}
          onChange={(assigneeId) => onSave({ assigneeId })}
        />
        {!isEpic && (
          <EpicSelect
            projectKey={projectKey}
            value={ticket.epic?.key ?? null}
            disabled={saving}
            onChange={(epicKey) => onSave({ epicKey })}
          />
        )}
        {!isEpic && (
          <SprintSelect
            projectKey={projectKey}
            value={ticket.sprintId}
            disabled={saving}
            onChange={(sprintId) => onSave({ sprintId })}
          />
        )}
        {ticket.pullRequests.length > 0 && (
          <Field label="Pull requests">
            <Stack spacing={1.25} sx={{ overflowWrap: 'anywhere' }}>
              {ticket.pullRequests.map((pr) => (
                <Box key={pr.url}>
                  <Link href={pr.url} target="_blank" rel="noopener noreferrer">
                    {pr.repository}#{pr.number}
                  </Link>
                  <Typography variant="body2">{pr.title}</Typography>
                  <Typography variant="caption" color="textSecondary">
                    {label(pr.state)}
                    {pr.state === 'OPEN' && pr.draft && ' · Draft'}
                    {pr.disconnected ? ' · Disconnected · Last CI: ' : ' · CI: '}
                    {label(pr.checks)}
                  </Typography>
                </Box>
              ))}
            </Stack>
          </Field>
        )}
        <Divider />
        <Field label="Reporter">
          <UserLabel user={ticket.reporter} />
        </Field>
        <Field label="Created">
          <RelativeTime iso={ticket.createdAt} />
        </Field>
        <Field label="Updated">
          <RelativeTime iso={ticket.updatedAt} />
        </Field>
      </Stack>
    </Paper>
  )
}

type SprintSelectProps = {
  projectKey: string
  value: number | null
  disabled: boolean
  onChange: (sprintId: number | null) => void
}

/** Backlog and the planned and active sprints. A closed sprint (done tickets stay there) is shown
 * but cannot be chosen. */
function SprintSelect({ projectKey, value, disabled, onChange }: SprintSelectProps) {
  const { data: sprints = [] } = useListSprintsQuery({ key: projectKey })
  const options = sprints.filter((s) => s.state !== 'CLOSED' || s.id === value)
  const selected = options.some((s) => s.id === value) ? String(value) : ''
  return (
    <TextField
      select
      label="Sprint"
      value={selected}
      disabled={disabled}
      onChange={(e) => onChange(e.target.value ? Number(e.target.value) : null)}
      slotProps={{ select: { displayEmpty: true }, inputLabel: { shrink: true } }}
      fullWidth
    >
      <MenuItem value="">Backlog</MenuItem>
      {options.map((s) => (
        <MenuItem key={s.id} value={String(s.id)} disabled={s.state === 'CLOSED'}>
          {s.name}
          {s.state !== 'PLANNED' && ` (${label(s.state)})`}
        </MenuItem>
      ))}
    </TextField>
  )
}

function Field({ label, children }: { label: string; children: ReactNode }) {
  return (
    <Box sx={{ px: 1.75 }}>
      <Typography variant="caption" color="textSecondary" component="div">
        {label}
      </Typography>
      <Typography component="div">{children}</Typography>
    </Box>
  )
}
