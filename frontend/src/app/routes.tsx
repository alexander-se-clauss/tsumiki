import { Navigate, type RouteObject } from 'react-router'
import { UsersPage } from '../features/admin/UsersPage'
import { LoginPage } from '../features/auth/LoginPage'
import { RequireAuth } from '../features/auth/RequireAuth'
import { ProjectPage } from '../features/projects/ProjectPage'
import { ProjectsPage } from '../features/projects/ProjectsPage'
import { TicketPage } from '../features/tickets/TicketPage'
import { AppLayout } from './AppLayout'

export const routes: RouteObject[] = [
  { path: '/login', element: <LoginPage /> },
  {
    element: <RequireAuth />,
    children: [
      {
        element: <AppLayout />,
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
]
