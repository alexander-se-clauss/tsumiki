import BugReport from '@mui/icons-material/BugReport'
import Flag from '@mui/icons-material/Flag'
import TaskAlt from '@mui/icons-material/TaskAlt'
import { Tooltip } from '@mui/material'
import { label, type TicketType } from './ticketMeta'

const ICONS = {
  EPIC: { Icon: Flag, color: '#7c3aed' },
  TASK: { Icon: TaskAlt, color: '#2563eb' },
  BUG: { Icon: BugReport, color: '#dc2626' },
}

export function TypeIcon({ type }: { type: TicketType }) {
  const { Icon, color } = ICONS[type]
  return (
    <Tooltip title={label(type)}>
      <Icon fontSize="small" sx={{ color, verticalAlign: 'middle' }} aria-label={label(type)} />
    </Tooltip>
  )
}
