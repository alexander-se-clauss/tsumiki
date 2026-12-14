import { Draggable, Droppable } from '@hello-pangea/dnd'
import Merge from '@mui/icons-material/Merge'
import { Box, Paper, Stack, Tooltip, Typography } from '@mui/material'
import { useNavigate } from 'react-router'
import type { TicketSummary } from '../../api/api'
import { ChecklistProgress } from '../../components/ChecklistProgress'
import { EpicChip } from '../../components/EpicChip'
import { PriorityIcon } from '../../components/PriorityIcon'
import { TicketKey } from '../../components/TicketKey'
import { label, STATUS_COLORS, type Status } from '../../components/ticketMeta'
import { TypeIcon } from '../../components/TypeIcon'
import { UserAvatar } from '../../components/UserLabel'

/** A status column: header with the ticket count and the cards as drop target. */
export function BoardLane({ status, tickets }: { status: Status; tickets: TicketSummary[] }) {
  return (
    <Box
      component="section"
      aria-label={label(status)}
      sx={{
        flex: 1,
        minWidth: 0,
        display: 'flex',
        flexDirection: 'column',
        bgcolor: 'grey.50',
        border: 1,
        borderColor: 'grey.100',
        borderRadius: 2.5,
      }}
    >
      <Typography
        variant="subtitle2"
        component="h2"
        sx={{ display: 'flex', alignItems: 'center', gap: 1, px: 1.5, pt: 1.25, pb: 1 }}
      >
        <Box
          component="span"
          sx={{ width: 8, height: 8, borderRadius: '50%', bgcolor: STATUS_COLORS[status].dot }}
        />
        {label(status)}{' '}
        <Box component="span" sx={{ color: 'text.secondary', fontWeight: 500 }}>
          · {tickets.length}
        </Box>
      </Typography>
      <Droppable droppableId={status}>
        {(provided, snapshot) => (
          <Box
            ref={provided.innerRef}
            {...provided.droppableProps}
            sx={{
              flex: 1,
              minHeight: 80,
              overflowY: 'auto',
              px: 0.75,
              pb: 0.75,
              borderRadius: '0 0 10px 10px',
              transition: 'background-color 120ms',
              bgcolor: snapshot.isDraggingOver ? 'grey.100' : undefined,
            }}
          >
            {tickets.map((ticket, index) => (
              <BoardCard key={ticket.key} ticket={ticket} index={index} />
            ))}
            {provided.placeholder}
          </Box>
        )}
      </Droppable>
    </Box>
  )
}

const PR_COLORS = { OPEN: 'success.main', MERGED: '#8250df', CLOSED: 'text.secondary' }

function BoardCard({ ticket, index }: { ticket: TicketSummary; index: number }) {
  const navigate = useNavigate()
  const state = ticket.pullRequestState
  const prLabel = state ? `Pull request: ${label(state)}` : undefined
  return (
    <Draggable draggableId={ticket.key} index={index}>
      {(provided, snapshot) => (
        <Paper
          ref={provided.innerRef}
          {...provided.draggableProps}
          {...provided.dragHandleProps}
          onClick={() => navigate(`/t/${ticket.key}`)}
          sx={{
            p: 1.25,
            mb: 0.75,
            display: 'grid',
            gridTemplateColumns: 'minmax(0, 1fr)',
            gap: 1,
            cursor: 'pointer',
            borderColor: snapshot.isDragging ? 'grey.300' : 'divider',
            boxShadow: snapshot.isDragging
              ? '0 8px 24px rgba(28, 27, 26, 0.12)'
              : '0 1px 2px rgba(28, 27, 26, 0.04)',
            transition: 'border-color 120ms, box-shadow 120ms',
            '&:hover': { borderColor: 'grey.300', boxShadow: '0 2px 6px rgba(28, 27, 26, 0.06)' },
          }}
        >
          <Stack direction="row" spacing={0.75} sx={{ alignItems: 'center', minHeight: 24 }}>
            <TypeIcon type={ticket.type} />
            <Box sx={{ flex: 1, minWidth: 0, overflow: 'hidden', textOverflow: 'ellipsis' }}>
              <TicketKey ticketKey={ticket.key} />
            </Box>
            {state && (
              <Tooltip title={prLabel}>
                <Merge titleAccess={prLabel} sx={{ fontSize: 18, color: PR_COLORS[state] }} />
              </Tooltip>
            )}
            <ChecklistProgress checklist={ticket.checklist} />
            <PriorityIcon priority={ticket.priority} />
            {ticket.assignee && (
              <Tooltip title={ticket.assignee.name}>
                <span>
                  <UserAvatar user={ticket.assignee} size={24} />
                </span>
              </Tooltip>
            )}
          </Stack>
          <Typography
            sx={{
              display: '-webkit-box',
              WebkitLineClamp: 3,
              WebkitBoxOrient: 'vertical',
              overflow: 'hidden',
              fontWeight: 500,
              overflowWrap: 'anywhere',
            }}
          >
            {ticket.title}
          </Typography>
          {ticket.epic && (
            <Box sx={{ display: 'flex', minWidth: 0 }}>
              <EpicChip epic={ticket.epic} maxWidth="100%" />
            </Box>
          )}
        </Paper>
      )}
    </Draggable>
  )
}
