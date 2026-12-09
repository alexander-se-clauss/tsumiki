import KeyboardArrowDown from '@mui/icons-material/KeyboardArrowDown'
import KeyboardArrowUp from '@mui/icons-material/KeyboardArrowUp'
import KeyboardDoubleArrowUp from '@mui/icons-material/KeyboardDoubleArrowUp'
import DragHandle from '@mui/icons-material/DragHandle'
import { Tooltip } from '@mui/material'
import { label, type Priority } from './ticketMeta'

const ICONS = {
  URGENT: { Icon: KeyboardDoubleArrowUp, color: '#dc2626' },
  HIGH: { Icon: KeyboardArrowUp, color: '#ea580c' },
  MEDIUM: { Icon: DragHandle, color: '#ca8a04' },
  LOW: { Icon: KeyboardArrowDown, color: '#2563eb' },
}

export function PriorityIcon({ priority }: { priority: Priority }) {
  const { Icon, color } = ICONS[priority]
  const text = `${label(priority)} priority`
  return (
    <Tooltip title={text}>
      <Icon fontSize="small" sx={{ color, verticalAlign: 'middle' }} aria-label={text} />
    </Tooltip>
  )
}
