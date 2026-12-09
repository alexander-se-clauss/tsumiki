import { useParams } from 'react-router'
import { PageHeader } from '../../components/PageHeader'

// Ticket details follow in step 9.
export function TicketPage() {
  return <PageHeader title={useParams().ticketKey} />
}
