import { Box, Button, CardActionArea, Paper, Typography } from '@mui/material'
import { useState } from 'react'
import { Link } from 'react-router'
import { listPolling, useListProjectsQuery } from '../../api/api'
import { ErrorAlert } from '../../components/ErrorAlert'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'
import { PageHeader } from '../../components/PageHeader'
import { useDocumentTitle } from '../../components/useDocumentTitle'
import { CreateProjectDialog } from './CreateProjectDialog'

export function ProjectsPage() {
  useDocumentTitle('Projects')
  const { data: projects, error, isLoading } = useListProjectsQuery(undefined, listPolling)
  const [creating, setCreating] = useState(false)

  return (
    <>
      <PageHeader
        title="Projects"
        actions={
          <Button variant="contained" onClick={() => setCreating(true)}>
            Create project
          </Button>
        }
      />
      {isLoading && <LoadingSkeleton />}
      <ErrorAlert error={error} />
      {projects?.length === 0 && (
        <Paper sx={{ p: 4, textAlign: 'center' }}>
          <Typography color="text.secondary">
            No projects yet. Create one to start tracking work.
          </Typography>
        </Paper>
      )}
      {projects && projects.length > 0 && (
        <Box
          sx={{
            display: 'grid',
            gridTemplateColumns: 'repeat(auto-fill, minmax(260px, 1fr))',
            gap: 2,
          }}
        >
          {projects.map((p) => (
            <Paper
              key={p.key}
              sx={{ '&:hover': { borderColor: 'grey.300' }, transition: 'border-color 120ms' }}
            >
              <CardActionArea component={Link} to={`/p/${p.key}`} sx={{ p: 2, height: '100%' }}>
                <Typography variant="caption" color="text.secondary" sx={{ fontWeight: 600 }}>
                  {p.key}
                </Typography>
                <Typography variant="h2" sx={{ fontSize: '1rem' }}>
                  {p.name}
                </Typography>
                {p.description && (
                  <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>
                    {p.description}
                  </Typography>
                )}
              </CardActionArea>
            </Paper>
          ))}
        </Box>
      )}
      {creating && <CreateProjectDialog onClose={() => setCreating(false)} />}
    </>
  )
}
