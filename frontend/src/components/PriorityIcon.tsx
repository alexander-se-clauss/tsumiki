import KeyboardArrowDown from '@mui/icons-material/KeyboardArrowDown'
import KeyboardArrowUp from '@mui/icons-material/KeyboardArrowUp'
import KeyboardDoubleArrowUp from '@mui/icons-material/KeyboardDoubleArrowUp'
import DragHandle from '@mui/icons-material/DragHandle'
import { Tooltip } from '@mui/material'
import { label, type Priority } from './ticketMeta'

const ICONS = {
  URGENT: { Icon: KeyboardDoubleArrowUp, color: '#d0453a' },
  HIGH: { Icon: KeyboardArrowUp, color: '#d97a2b' },
  MEDIUM: { Icon: DragHandle, color: '#b5b1ab' },
  LOW: { Icon: KeyboardArrowDown, color: '#4f8fc0' },
}

export function PriorityIcon({ priority }: { priority: Priority }) {
  const { Icon, color } = ICONS[priority]
  const text = `${label(priority)} priority`
  return (
    <Tooltip title={text}>
      <Icon
        sx={{ fontSize: 18, color, verticalAlign: 'middle', flexShrink: 0 }}
        aria-label={text}
      />
    </Tooltip>
  )
}
