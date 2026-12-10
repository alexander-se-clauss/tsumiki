import { Navigate, Route, Routes, useParams } from 'react-router'
import { useGetProjectQuery } from '../../api/api'
import { ErrorAlert } from '../../components/ErrorAlert'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'
import { useDocumentTitle } from '../../components/useDocumentTitle'
import { ActivityTab } from '../activity/ActivityTab'
import { BacklogTab } from '../backlog/BacklogTab'
import { BoardTab } from '../board/BoardTab'
import { EpicsTab } from '../epics/EpicsTab'
import { TicketsTab } from '../tickets/TicketsTab'
import { SettingsTab } from './SettingsTab'

const TABS = ['board', 'backlog', 'epics', 'tickets', 'activity', 'settings']

/** A project's pages; the navigation between them lives in the sidebar. */
export function ProjectPage() {
  const params = useParams()
  const key = params.key ?? ''
  const tab = params['*']?.split('/')[0] ?? ''
  const { data: project, error } = useGetProjectQuery({ key })
  useDocumentTitle(
    TABS.includes(tab) ? `${tab.charAt(0).toUpperCase()}${tab.slice(1)} · ${key}` : key,
  )

  if (error) {
    return <ErrorAlert error={error} />
  }
  if (!project) {
    return <LoadingSkeleton />
  }
  return (
    <Routes>
      <Route index element={<Navigate to="board" replace />} />
      <Route path="board" element={<BoardTab projectKey={key} />} />
      <Route path="backlog" element={<BacklogTab projectKey={key} />} />
      <Route path="epics" element={<EpicsTab projectKey={key} />} />
      <Route path="tickets" element={<TicketsTab projectKey={key} />} />
      <Route path="activity" element={<ActivityTab key={key} projectKey={key} />} />
      <Route path="settings" element={<SettingsTab project={project} />} />
    </Routes>
  )
}
