import { Button, Tab, Tabs, Typography } from '@mui/material'
import { useState } from 'react'
import { Navigate, Route, Link as RouterLink, Routes, useParams } from 'react-router'
import { useGetProjectQuery } from '../../api/api'
import { ErrorAlert } from '../../components/ErrorAlert'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'
import { PageHeader } from '../../components/PageHeader'
import { useDocumentTitle } from '../../components/useDocumentTitle'
import { BacklogTab } from '../backlog/BacklogTab'
import { BoardTab } from '../board/BoardTab'
import { EpicsTab } from '../epics/EpicsTab'
import { CreateTicketDialog } from '../tickets/CreateTicketDialog'
import { TicketsTab } from '../tickets/TicketsTab'
import { SettingsTab } from './SettingsTab'

const TABS = [
  { label: 'Board', path: 'board' },
  { label: 'Backlog', path: 'backlog' },
  { label: 'Epics', path: 'epics' },
  { label: 'Tickets', path: 'tickets' },
  { label: 'Settings', path: 'settings' },
]

export function ProjectPage() {
  const params = useParams()
  const key = params.key ?? ''
  const tab = params['*']?.split('/')[0]
  const { data: project, error } = useGetProjectQuery({ key })
  const [creating, setCreating] = useState(false)
  const tabLabel = TABS.find((t) => t.path === tab)?.label
  useDocumentTitle(tabLabel ? `${tabLabel} · ${key}` : key)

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
        {TABS.map((t) => (
          <Tab
            key={t.path}
            label={t.label}
            value={t.path}
            component={RouterLink}
            to={`/p/${key}/${t.path}`}
          />
        ))}
      </Tabs>
      <Routes>
        <Route index element={<Navigate to="board" replace />} />
        <Route path="board" element={<BoardTab projectKey={key} />} />
        <Route path="backlog" element={<BacklogTab projectKey={key} />} />
        <Route path="epics" element={<EpicsTab projectKey={key} />} />
        <Route path="tickets" element={<TicketsTab projectKey={key} />} />
        <Route path="settings" element={<SettingsTab project={project} />} />
      </Routes>
      {creating && <CreateTicketDialog projectKey={key} onClose={() => setCreating(false)} />}
    </>
  )
}
