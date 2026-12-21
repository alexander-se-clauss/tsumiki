import { CardActionArea, Paper, Typography } from '@mui/material'
import { Link } from 'react-router'
import { listPolling, useListSprintsQuery, type ProjectView } from '../../api/api'
import { daysLeft } from '../../components/format'

/** A project in the project grid. All cards have the same height; longer texts are cut off. */
export function ProjectCard({ project }: { project: ProjectView }) {
  const { data: sprints } = useListSprintsQuery({ key: project.key, state: 'ACTIVE' }, listPolling)
  const sprint = sprints?.[0]

  return (
    <Paper sx={{ '&:hover': { borderColor: 'grey.300' }, transition: 'border-color 120ms' }}>
      <CardActionArea
        component={Link}
        to={`/p/${project.key}`}
        sx={{
          p: 2,
          height: 168,
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'stretch',
          justifyContent: 'flex-start',
        }}
      >
        <Typography variant="caption" color="textSecondary" noWrap sx={{ fontWeight: 600 }}>
          {project.key}
        </Typography>
        <Typography
          variant="h2"
          noWrap
          title={project.name}
          sx={{ fontSize: '1rem', flexShrink: 0 }}
        >
          {project.name}
        </Typography>
        <Typography
          variant="body2"
          color="textSecondary"
          sx={{
            mt: 0.5,
            display: '-webkit-box',
            WebkitLineClamp: 3,
            WebkitBoxOrient: 'vertical',
            overflow: 'hidden',
            overflowWrap: 'anywhere',
          }}
        >
          {project.description}
        </Typography>
        {sprints && (
          <Typography
            variant="caption"
            color="textSecondary"
            noWrap
            sx={{ mt: 'auto', pt: 1, flexShrink: 0 }}
          >
            {sprint
              ? [sprint.name, sprint.endDate && daysLeft(sprint.endDate)]
                  .filter(Boolean)
                  .join(' · ')
              : 'No active sprint'}
          </Typography>
        )}
      </CardActionArea>
    </Paper>
  )
}
