import BugReport from '@mui/icons-material/BugReport'
import Flag from '@mui/icons-material/Flag'
import TaskAlt from '@mui/icons-material/TaskAlt'
import { Tooltip } from '@mui/material'
import { label, type TicketType } from './ticketMeta'

const ICONS = {
  EPIC: { Icon: Flag, color: '#8b6fc0' },
  TASK: { Icon: TaskAlt, color: '#4f8fc0' },
  BUG: { Icon: BugReport, color: '#d0453a' },
}

export function TypeIcon({ type }: { type: TicketType }) {
  const { Icon, color } = ICONS[type]
  return (
    <Tooltip title={label(type)}>
      <Icon
        sx={{ fontSize: 18, color, verticalAlign: 'middle', flexShrink: 0 }}
        aria-label={label(type)}
      />
    </Tooltip>
  )
}
