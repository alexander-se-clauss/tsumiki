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
  Typography,
} from '@mui/material'
import { useNavigate, useSearchParams } from 'react-router'
import { listPolling, useListTicketsQuery, type ListTicketsApiArg } from '../../api/api'
import { ErrorAlert } from '../../components/ErrorAlert'
import { formatDateTime } from '../../components/format'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'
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
      <TicketFilters projectKey={projectKey} />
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
                  <TableCell>{sortHeader('order')}</TableCell>
                  <TableCell>Type</TableCell>
                  <TableCell sx={{ width: '40%' }}>Title</TableCell>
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
                      <TicketKey ticketKey={t.key} />
                    </TableCell>
                    <TableCell>
                      <TypeIcon type={t.type} />
                    </TableCell>
                    <TableCell>{t.title}</TableCell>
                    <TableCell>
                      <StatusChip status={t.status} />
                    </TableCell>
                    <TableCell>
                      <PriorityIcon priority={t.priority} />
                    </TableCell>
                    <TableCell>
                      <UserLabel user={t.assignee} />
                    </TableCell>
                    <TableCell>{t.epic?.title}</TableCell>
                    <TableCell sx={{ whiteSpace: 'nowrap' }}>
                      {formatDateTime(t.updatedAt)}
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
