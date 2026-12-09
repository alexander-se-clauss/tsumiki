import { Link } from '@mui/material'
import { Link as RouterLink } from 'react-router'

/** A ticket key as a quiet link, e.g. `APP-42`. */
export function TicketKey({ ticketKey }: { ticketKey: string }) {
  return (
    <Link
      component={RouterLink}
      to={`/t/${ticketKey}`}
      underline="hover"
      color="text.secondary"
      onClick={(e) => e.stopPropagation()}
      sx={{
        typography: 'caption',
        fontWeight: 500,
        whiteSpace: 'nowrap',
        fontVariantNumeric: 'tabular-nums',
        '&:hover': { color: 'text.primary' },
      }}
    >
      {ticketKey}
    </Link>
  )
}
