import { Container } from '@mui/material'
import { Navigate, Outlet, useLocation } from 'react-router'
import { useMeQuery } from '../../api/api'
import { ErrorAlert } from '../../components/ErrorAlert'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'

/** Renders the protected routes for a logged-in user, otherwise redirects to the login page and
 * remembers where the user wanted to go. */
export function RequireAuth() {
  const location = useLocation()
  const { data: me, error } = useMeQuery()

  if (me) {
    return <Outlet />
  }
  if (error && 'status' in error && error.status === 401) {
    return <Navigate to="/login" replace state={{ from: location }} />
  }
  return (
    <Container maxWidth="lg" sx={{ py: 4 }}>
      {error ? <ErrorAlert error={error} /> : <LoadingSkeleton />}
    </Container>
  )
}
