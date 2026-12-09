import AccountCircle from '@mui/icons-material/AccountCircle'
import {
  Alert,
  AppBar,
  Box,
  Container,
  IconButton,
  Link,
  ListItemText,
  Menu,
  MenuItem,
  Select,
  Toolbar,
} from '@mui/material'
import { useState } from 'react'
import { Link as RouterLink, Outlet, useMatch, useNavigate } from 'react-router'
import { listPolling, useListProjectsQuery, useLogoutMutation, useMeQuery } from '../api/api'
import { baseApi } from '../api/baseApi'
import { useOnline } from '../components/useOnline'
import { ChangePasswordDialog } from '../features/auth/ChangePasswordDialog'
import { useAppDispatch } from './hooks'

export function AppLayout() {
  const online = useOnline()
  return (
    <>
      <AppBar position="sticky">
        <Toolbar variant="dense" sx={{ gap: 2 }}>
          <Link
            component={RouterLink}
            to="/"
            underline="none"
            color="inherit"
            sx={{ fontWeight: 600, fontSize: '1.0625rem' }}
          >
            Tsumiki
          </Link>
          <ProjectSwitcher />
          <Box sx={{ flexGrow: 1 }} />
          <UserMenu />
        </Toolbar>
      </AppBar>
      {!online && (
        <Alert severity="warning" sx={{ borderRadius: 0 }}>
          You are offline. Changes cannot be saved until the connection is back.
        </Alert>
      )}
      <Container maxWidth="lg" component="main" sx={{ py: 4 }}>
        <Outlet />
      </Container>
    </>
  )
}

function ProjectSwitcher() {
  const { data: projects } = useListProjectsQuery(undefined, listPolling)
  const current = useMatch('/p/:key/*')?.params.key
  const navigate = useNavigate()

  if (!projects?.length) {
    return null
  }
  return (
    <Select
      value={projects.some((p) => p.key === current) ? current : ''}
      onChange={(e) => navigate(`/p/${e.target.value}`)}
      displayEmpty
      inputProps={{ 'aria-label': 'Project' }}
      renderValue={(key) => key || 'Select project'}
      sx={{ minWidth: 160 }}
    >
      {projects.map((p) => (
        <MenuItem key={p.key} value={p.key}>
          <ListItemText primary={p.name} secondary={p.key} />
        </MenuItem>
      ))}
    </Select>
  )
}

function UserMenu() {
  const { data: me } = useMeQuery()
  const [anchor, setAnchor] = useState<HTMLElement | null>(null)
  const [changingPassword, setChangingPassword] = useState(false)
  const [logout] = useLogoutMutation()
  const dispatch = useAppDispatch()
  const navigate = useNavigate()

  async function signOut() {
    setAnchor(null)
    await logout()
    navigate('/login')
    dispatch(baseApi.util.resetApiState())
  }

  return (
    <>
      <IconButton aria-label="User menu" onClick={(e) => setAnchor(e.currentTarget)}>
        <AccountCircle />
      </IconButton>
      <Menu anchorEl={anchor} open={Boolean(anchor)} onClose={() => setAnchor(null)}>
        {me && (
          <MenuItem disabled>
            <ListItemText primary={me.name} secondary={me.login} />
          </MenuItem>
        )}
        {me?.type === 'HUMAN' && (
          <MenuItem
            onClick={() => {
              setAnchor(null)
              setChangingPassword(true)
            }}
          >
            Change password
          </MenuItem>
        )}
        {me?.admin && (
          <MenuItem component={RouterLink} to="/admin/users" onClick={() => setAnchor(null)}>
            Admin
          </MenuItem>
        )}
        <MenuItem onClick={signOut}>Sign out</MenuItem>
      </Menu>
      {changingPassword && <ChangePasswordDialog onClose={() => setChangingPassword(false)} />}
    </>
  )
}
