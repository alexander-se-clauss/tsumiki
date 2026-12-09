import { Tab, Tabs, Typography } from '@mui/material'
import { useParams } from 'react-router'
import { useGetProjectQuery } from '../../api/api'
import { ErrorAlert } from '../../components/ErrorAlert'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'
import { PageHeader } from '../../components/PageHeader'

// The tabs get their content in later steps; until then they are disabled.
const TABS = ['Board', 'Backlog', 'Epics', 'Tickets', 'Settings']

export function ProjectPage() {
  const key = useParams().key ?? ''
  const { data: project, error } = useGetProjectQuery({ key })

  if (error) {
    return <ErrorAlert error={error} />
  }
  if (!project) {
    return <LoadingSkeleton />
  }
  return (
    <>
      <PageHeader title={project.name} />
      {project.description && (
        <Typography color="text.secondary" sx={{ mt: -2, mb: 2 }}>
          {project.description}
        </Typography>
      )}
      <Tabs value={false} sx={{ borderBottom: 1, borderColor: 'divider' }}>
        {TABS.map((label) => (
          <Tab key={label} label={label} disabled />
        ))}
      </Tabs>
    </>
  )
}
