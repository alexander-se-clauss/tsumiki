import { Alert, AlertTitle, Box, Button } from '@mui/material'
import { useRouteError } from 'react-router'
import { useDocumentTitle } from './useDocumentTitle'

/** Error boundary of the router: an unexpected error while rendering a page shows this instead
 * of a blank screen. */
export function RouteError() {
  const error = useRouteError()
  useDocumentTitle('Error')
  return (
    <Box sx={{ p: 4 }}>
      <Alert
        severity="error"
        action={
          <Button color="inherit" onClick={() => window.location.reload()}>
            Reload
          </Button>
        }
      >
        <AlertTitle>Something went wrong</AlertTitle>
        {error instanceof Error ? error.message : 'An unexpected error occurred.'}
      </Alert>
    </Box>
  )
}
