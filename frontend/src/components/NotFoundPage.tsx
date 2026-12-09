import { Link, Typography } from '@mui/material'
import { Link as RouterLink } from 'react-router'
import { PageHeader } from './PageHeader'

export function NotFoundPage() {
  return (
    <>
      <PageHeader title="Page not found" />
      <Typography color="text.secondary">
        This page does not exist.{' '}
        <Link component={RouterLink} to="/">
          Back to the projects
        </Link>
      </Typography>
    </>
  )
}
