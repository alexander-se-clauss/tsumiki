import { Draggable, Droppable } from '@hello-pangea/dnd'
import { Box, Paper, Stack, Tooltip, Typography } from '@mui/material'
import { useNavigate } from 'react-router'
import type { TicketSummary } from '../../api/api'
import { EpicChip } from '../../components/EpicChip'
import { PriorityIcon } from '../../components/PriorityIcon'
import { TicketKey } from '../../components/TicketKey'
import { label, type Status } from '../../components/ticketMeta'
import { TypeIcon } from '../../components/TypeIcon'
import { UserAvatar } from '../../components/UserLabel'

/** A status column: header with the ticket count and the cards as drop target. */
export function BoardLane({ status, tickets }: { status: Status; tickets: TicketSummary[] }) {
  return (
    <Paper
      variant="outlined"
      component="section"
      aria-label={label(status)}
      sx={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', bgcolor: 'grey.50' }}
    >
      <Typography
        variant="subtitle2"
        component="h2"
        sx={{ px: 1.5, pt: 1.5, pb: 1, color: 'text.secondary' }}
      >
        {label(status)} · {tickets.length}
      </Typography>
      <Droppable droppableId={status}>
        {(provided, snapshot) => (
          <Box
            ref={provided.innerRef}
            {...provided.droppableProps}
            sx={{
              flex: 1,
              minHeight: 80,
              // The lanes scroll on their own so the board header and filters stay in view.
              maxHeight: 'calc(100vh - 320px)',
              overflowY: 'auto',
              px: 1,
              pb: 1,
              bgcolor: snapshot.isDraggingOver ? 'action.hover' : undefined,
            }}
          >
            {tickets.map((ticket, index) => (
              <BoardCard key={ticket.key} ticket={ticket} index={index} />
            ))}
            {provided.placeholder}
          </Box>
        )}
      </Droppable>
    </Paper>
  )
}

function BoardCard({ ticket, index }: { ticket: TicketSummary; index: number }) {
  const navigate = useNavigate()
  return (
    <Draggable draggableId={ticket.key} index={index}>
      {(provided, snapshot) => (
        <Paper
          ref={provided.innerRef}
          {...provided.draggableProps}
          {...provided.dragHandleProps}
          variant="outlined"
          onClick={() => navigate(`/t/${ticket.key}`)}
          sx={{
            p: 1.25,
            mb: 1,
            cursor: 'pointer',
            boxShadow: snapshot.isDragging ? 3 : undefined,
            '&:hover': { borderColor: 'primary.light' },
          }}
        >
          <Typography
            variant="body2"
            sx={{
              display: '-webkit-box',
              WebkitLineClamp: 2,
              WebkitBoxOrient: 'vertical',
              overflow: 'hidden',
              mb: 1,
            }}
          >
            {ticket.title}
          </Typography>
          {ticket.epic && (
            <Box sx={{ mb: 1, display: 'flex' }}>
              <EpicChip epic={ticket.epic} maxWidth="100%" />
            </Box>
          )}
          <Stack direction="row" spacing={0.75} sx={{ alignItems: 'center' }}>
            <TypeIcon type={ticket.type} />
            <Box sx={{ flex: 1, minWidth: 0, overflow: 'hidden' }}>
              <TicketKey ticketKey={ticket.key} />
            </Box>
            <PriorityIcon priority={ticket.priority} />
            {ticket.assignee && (
              <Tooltip title={ticket.assignee.name}>
                <span>
                  <UserAvatar user={ticket.assignee} />
                </span>
              </Tooltip>
            )}
          </Stack>
        </Paper>
      )}
    </Draggable>
  )
}
