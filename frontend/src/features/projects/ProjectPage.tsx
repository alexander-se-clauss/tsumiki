import { Button, Tab, Tabs, Typography } from '@mui/material'
import { useState } from 'react'
import { Navigate, Route, Link as RouterLink, Routes, useParams } from 'react-router'
import { useGetProjectQuery } from '../../api/api'
import { ErrorAlert } from '../../components/ErrorAlert'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'
import { PageHeader } from '../../components/PageHeader'
import { BacklogTab } from '../backlog/BacklogTab'
import { BoardTab } from '../board/BoardTab'
import { CreateTicketDialog } from '../tickets/CreateTicketDialog'
import { TicketsTab } from '../tickets/TicketsTab'

// Tabs without a path get their content in later steps; until then they are disabled.
const TABS = [
  { label: 'Board', path: 'board' },
  { label: 'Backlog', path: 'backlog' },
  { label: 'Epics' },
  { label: 'Tickets', path: 'tickets' },
  { label: 'Settings' },
]

export function ProjectPage() {
  const params = useParams()
  const key = params.key ?? ''
  const tab = params['*']?.split('/')[0]
  const { data: project, error } = useGetProjectQuery({ key })
  const [creating, setCreating] = useState(false)

  if (error) {
    return <ErrorAlert error={error} />
  }
  if (!project) {
    return <LoadingSkeleton />
  }
  return (
    <>
      <PageHeader
        title={project.name}
        actions={
          <Button variant="contained" onClick={() => setCreating(true)}>
            Create ticket
          </Button>
        }
      />
      {project.description && (
        <Typography color="text.secondary" sx={{ mt: -2, mb: 2 }}>
          {project.description}
        </Typography>
      )}
      <Tabs
        value={TABS.some((t) => t.path === tab) ? tab : false}
        sx={{ borderBottom: 1, borderColor: 'divider', mb: 3 }}
      >
        {TABS.map((t) =>
          t.path ? (
            <Tab
              key={t.label}
              label={t.label}
              value={t.path}
              component={RouterLink}
              to={`/p/${key}/${t.path}`}
            />
          ) : (
            <Tab key={t.label} label={t.label} disabled />
          ),
        )}
      </Tabs>
      <Routes>
        <Route index element={<Navigate to="board" replace />} />
        <Route path="board" element={<BoardTab projectKey={key} />} />
        <Route path="backlog" element={<BacklogTab projectKey={key} />} />
        <Route path="tickets" element={<TicketsTab projectKey={key} />} />
      </Routes>
      {creating && <CreateTicketDialog projectKey={key} onClose={() => setCreating(false)} />}
    </>
  )
}
