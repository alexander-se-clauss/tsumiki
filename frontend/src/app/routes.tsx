import { Navigate, type RouteObject } from 'react-router'
import { RouteError } from '../components/RouteError'
import { UsersPage } from '../features/admin/UsersPage'
import { LoginPage } from '../features/auth/LoginPage'
import { RequireAuth } from '../features/auth/RequireAuth'
import { ProjectPage } from '../features/projects/ProjectPage'
import { ProjectsPage } from '../features/projects/ProjectsPage'
import { TicketPage } from '../features/tickets/TicketPage'
import { AppLayout } from './AppLayout'

// Errors while rendering a page are caught inside the layout, so the app bar stays usable;
// the outer error element catches errors in the shell itself.
export const routes: RouteObject[] = [
  {
    errorElement: <RouteError />,
    children: [
      { path: '/login', element: <LoginPage /> },
      {
        element: <RequireAuth />,
        children: [
          {
            element: <AppLayout />,
            children: [
              {
                errorElement: <RouteError />,
                children: [
                  { path: '/', element: <ProjectsPage /> },
                  { path: '/p/:key/*', element: <ProjectPage /> },
                  { path: '/t/:ticketKey', element: <TicketPage /> },
                  { path: '/admin/users', element: <UsersPage /> },
                  { path: '*', element: <Navigate to="/" replace /> },
                ],
              },
            ],
          },
        ],
      },
    ],
  },
]
