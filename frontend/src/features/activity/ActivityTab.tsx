import { Box, Button, Divider, Link, Paper, Stack, Typography } from '@mui/material'
import { useState } from 'react'
import { Link as RouterLink } from 'react-router'
import { listPolling, useListActivityQuery, type ActivityItem } from '../../api/api'
import { ErrorAlert } from '../../components/ErrorAlert'
import { formatDateTime } from '../../components/format'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'
import { MarkdownView } from '../../components/MarkdownView'
import { PageHeader } from '../../components/PageHeader'
import { systemCommentText } from '../../components/ticketMeta'
import { TypeIcon } from '../../components/TypeIcon'
import { UserLabel } from '../../components/UserLabel'

const PAGE_SIZE = 50

/** Recent comments and changes of all tickets of a project, newest first. */
export function ActivityTab({ projectKey }: { projectKey: string }) {
  const [pages, setPages] = useState(1)
  const { data, error } = useListActivityQuery(
    { key: projectKey, page: 0, size: PAGE_SIZE },
    listPolling,
  )

  return (
    <>
      <PageHeader title="Activity" />
      {error ? (
        <ErrorAlert error={error} />
      ) : !data ? (
        <LoadingSkeleton rows={5} />
      ) : data.total === 0 ? (
        <Typography color="textSecondary" sx={{ py: 4, textAlign: 'center' }}>
          No activity yet. Comments and ticket changes show up here.
        </Typography>
      ) : (
        <>
          <Paper>
            <Stack divider={<Divider />}>
              {Array.from({ length: pages }, (_, page) => (
                <ActivityPage key={page} projectKey={projectKey} page={page} />
              ))}
            </Stack>
          </Paper>
          {data.total > pages * PAGE_SIZE && (
            <Button
              variant="outlined"
              onClick={() => setPages(pages + 1)}
              sx={{ mt: 2, alignSelf: 'center' }}
            >
              Load more
            </Button>
          )}
        </>
      )}
    </>
  )
}

/** One page of the log. Every loaded page polls, so new entries push older ones down across pages. */
function ActivityPage({ projectKey, page }: { projectKey: string; page: number }) {
  const { data, error } = useListActivityQuery(
    { key: projectKey, page, size: PAGE_SIZE },
    listPolling,
  )
  if (error) {
    return <ErrorAlert error={error} />
  }
  if (!data) {
    return <LoadingSkeleton />
  }
  return (
    <Stack divider={<Divider />}>
      {data.items.map((item) => (
        <ActivityRow key={item.comment.id} item={item} />
      ))}
    </Stack>
  )
}

function ActivityRow({ item: { ticket, comment } }: { item: ActivityItem }) {
  return (
    <Box component="article" sx={{ px: 2, py: 1.5 }}>
      <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center', typography: 'body2' }}>
        <Box sx={{ flexShrink: 0, maxWidth: 180, fontWeight: 500 }}>
          <UserLabel user={comment.author} />
        </Box>
        <Stack direction="row" spacing={0.75} sx={{ alignItems: 'center', flex: 1, minWidth: 0 }}>
          <TypeIcon type={ticket.type} />
          <Link
            component={RouterLink}
            to={`/t/${ticket.key}`}
            underline="hover"
            color="text.primary"
            noWrap
          >
            {ticket.key} {ticket.title}
          </Link>
        </Stack>
        <Typography variant="body2" color="textSecondary" sx={{ flexShrink: 0 }}>
          {formatDateTime(comment.createdAt)}
        </Typography>
      </Stack>
      <Box sx={{ mt: 0.5, pl: 3.75 }}>
        {comment.kind === 'SYSTEM' ? (
          <Typography variant="body2" color="textSecondary" noWrap>
            {systemCommentText(comment.body)}
          </Typography>
        ) : (
          // About 4 lines; the height limit covers code blocks and tables, which the clamp skips.
          <Box
            sx={{
              display: '-webkit-box',
              WebkitBoxOrient: 'vertical',
              WebkitLineClamp: 4,
              maxHeight: 120,
              overflow: 'hidden',
            }}
          >
            <MarkdownView markdown={comment.body} />
          </Box>
        )}
      </Box>
    </Box>
  )
}
