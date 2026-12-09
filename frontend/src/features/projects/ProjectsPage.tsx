import { Button, Chip, List, ListItemButton, ListItemText, Paper, Typography } from '@mui/material'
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
        <Paper>
          <List disablePadding>
            {projects.map((p, i) => (
              <ListItemButton
                key={p.key}
                component={Link}
                to={`/p/${p.key}`}
                divider={i < projects.length - 1}
              >
                <Chip label={p.key} size="small" sx={{ mr: 2, fontFamily: 'monospace' }} />
                <ListItemText primary={p.name} secondary={p.description || undefined} />
              </ListItemButton>
            ))}
          </List>
        </Paper>
      )}
      {creating && <CreateProjectDialog onClose={() => setCreating(false)} />}
    </>
  )
}
