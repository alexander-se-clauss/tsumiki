import { Link } from '@mui/material'
import { Link as RouterLink } from 'react-router'

export function TicketKey({ ticketKey }: { ticketKey: string }) {
  return (
    <Link
      component={RouterLink}
      to={`/t/${ticketKey}`}
      underline="hover"
      onClick={(e) => e.stopPropagation()}
      sx={{ fontWeight: 500, whiteSpace: 'nowrap' }}
    >
      {ticketKey}
    </Link>
  )
}
