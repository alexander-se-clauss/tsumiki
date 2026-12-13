import {
  Paper,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TablePagination,
  TableRow,
  TableSortLabel,
  Stack,
  Tooltip,
  Typography,
} from '@mui/material'
import { useNavigate, useSearchParams } from 'react-router'
import {
  listPolling,
  useLazyListTicketsQuery,
  useListTicketsQuery,
  type ListTicketsApiArg,
} from '../../api/api'
import { ErrorAlert } from '../../components/ErrorAlert'
import { EpicChip } from '../../components/EpicChip'
import { formatDateTime, formatShortDate } from '../../components/format'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'
import { PageHeader } from '../../components/PageHeader'
import { PriorityIcon } from '../../components/PriorityIcon'
import { StatusChip } from '../../components/StatusChip'
import { TicketKey } from '../../components/TicketKey'
import { TypeIcon } from '../../components/TypeIcon'
import { UserLabel } from '../../components/UserLabel'
import { TicketFilters } from './TicketFilters'

const PAGE_SIZE = 50

// Each sort has a fixed direction on the server (order asc, updated desc, priority urgent first).
const SORTS = { order: 'Key', priority: 'Priority', updated: 'Updated' }
type Sort = keyof typeof SORTS

/** Flat, filterable ticket table of a project. */
export function TicketsTab({ projectKey }: { projectKey: string }) {
  const [params, setParams] = useSearchParams()
  const navigate = useNavigate()
  const sort = (params.get('sort') ?? 'order') as Sort
  const page = Number(params.get('page') ?? 0)
  const query: ListTicketsApiArg = {
    key: projectKey,
    type: (params.get('type') ?? undefined) as ListTicketsApiArg['type'],
    status: params.getAll('status') as ListTicketsApiArg['status'],
    assignee: params.get('assignee') ?? undefined,
    epic: params.get('epic') ?? undefined,
    q: params.get('q') ?? undefined,
    sort,
    page,
    size: PAGE_SIZE,
  }
  const { data, error } = useListTicketsQuery(query, listPolling)
  const [fetchTickets] = useLazyListTicketsQuery()

  /** Enter in the search field opens the ticket if the search finds exactly one. */
  async function openSingleMatch(q: string) {
    const { data: result } = await fetchTickets({ ...query, q: q || undefined, page: 0 }, true)
    if (result?.total === 1) {
      navigate(`/t/${result.items[0].key}`)
    }
  }

  function setParam(name: 'sort' | 'page', value: string) {
    const next = new URLSearchParams(params)
    next.set(name, value)
    if (name === 'sort') {
      next.delete('page')
    }
    setParams(next)
  }

  function sortHeader(value: Sort) {
    return (
      <TableSortLabel active={sort === value} onClick={() => setParam('sort', value)} hideSortIcon>
        {SORTS[value]}
      </TableSortLabel>
    )
  }

  return (
    <>
      <PageHeader
        title="Tickets"
        meta={data && (data.total === 1 ? '1 ticket' : `${data.total} tickets`)}
      >
        <TicketFilters projectKey={projectKey} onSearchEnter={openSingleMatch} />
      </PageHeader>
      {error ? (
        <ErrorAlert error={error} />
      ) : !data ? (
        <LoadingSkeleton rows={5} />
      ) : data.total === 0 ? (
        <Typography color="text.secondary" sx={{ py: 4, textAlign: 'center' }}>
          No tickets match.
        </Typography>
      ) : (
        <Paper>
          <TableContainer>
            <Table>
              <TableHead>
                <TableRow>
                  <TableCell sx={{ width: 110 }}>{sortHeader('order')}</TableCell>
                  <TableCell>Title</TableCell>
                  <TableCell>Status</TableCell>
                  <TableCell>{sortHeader('priority')}</TableCell>
                  <TableCell>Assignee</TableCell>
                  <TableCell>Epic</TableCell>
                  <TableCell>{sortHeader('updated')}</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {data.items.map((t) => (
                  <TableRow
                    key={t.key}
                    hover
                    onClick={() => navigate(`/t/${t.key}`)}
                    sx={{ cursor: 'pointer' }}
                  >
                    <TableCell>
                      <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
                        <TypeIcon type={t.type} />
                        <TicketKey ticketKey={t.key} />
                      </Stack>
                    </TableCell>
                    <TableCell sx={{ fontSize: '0.875rem' }}>{t.title}</TableCell>
                    <TableCell>
                      <StatusChip status={t.status} />
                    </TableCell>
                    <TableCell>
                      <PriorityIcon priority={t.priority} />
                    </TableCell>
                    <TableCell sx={{ maxWidth: 180 }}>
                      <UserLabel user={t.assignee} />
                    </TableCell>
                    <TableCell sx={{ maxWidth: 200 }}>
                      {t.epic && <EpicChip epic={t.epic} maxWidth="100%" />}
                    </TableCell>
                    <TableCell sx={{ whiteSpace: 'nowrap', color: 'text.secondary' }}>
                      <Tooltip title={formatDateTime(t.updatedAt)}>
                        <span>{formatShortDate(new Date(t.updatedAt))}</span>
                      </Tooltip>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
          <TablePagination
            component="div"
            count={data.total}
            page={page}
            rowsPerPage={PAGE_SIZE}
            rowsPerPageOptions={[]}
            onPageChange={(_, next) => setParam('page', String(next))}
          />
        </Paper>
      )}
    </>
  )
}
