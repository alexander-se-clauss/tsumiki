import { Box, Button, Paper, Typography } from '@mui/material'
import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { listPolling, useListProjectsQuery } from '../../api/api'
import { ErrorAlert } from '../../components/ErrorAlert'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'
import { PageHeader } from '../../components/PageHeader'
import { useDocumentTitle } from '../../components/useDocumentTitle'
import { SearchFilter } from '../tickets/TicketFilters'
import { CreateProjectDialog } from './CreateProjectDialog'
import { ProjectCard } from './ProjectCard'

export function ProjectsPage() {
  useDocumentTitle('Projects')
  const { data: projects, error, isLoading } = useListProjectsQuery(undefined, listPolling)
  const [creating, setCreating] = useState(false)
  const [params] = useSearchParams()
  const q = (params.get('q') ?? '').toLowerCase()
  const matches = projects?.filter((p) => `${p.key} ${p.name}`.toLowerCase().includes(q)) ?? []

  return (
    <>
      <PageHeader
        title="Projects"
        actions={
          <Button variant="contained" onClick={() => setCreating(true)}>
            Create project
          </Button>
        }
      >
        <SearchFilter />
      </PageHeader>
      {isLoading && <LoadingSkeleton />}
      <ErrorAlert error={error} />
      {projects?.length === 0 && (
        <Paper sx={{ p: 4, textAlign: 'center' }}>
          <Typography color="textSecondary">
            No projects yet. Create one to start tracking work.
          </Typography>
        </Paper>
      )}
      {projects && projects.length > 0 && matches.length === 0 && (
        <Typography color="textSecondary">No projects match your search.</Typography>
      )}
      {matches.length > 0 && (
        <Box
          sx={{
            display: 'grid',
            gridTemplateColumns: 'repeat(auto-fill, minmax(260px, 1fr))',
            gap: 2,
          }}
        >
          {matches.map((p) => (
            <ProjectCard key={p.key} project={p} />
          ))}
        </Box>
      )}
      {creating && <CreateProjectDialog onClose={() => setCreating(false)} />}
    </>
  )
}
