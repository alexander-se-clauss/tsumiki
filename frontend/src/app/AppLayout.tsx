import Add from '@mui/icons-material/Add'
import AdminPanelSettingsOutlined from '@mui/icons-material/AdminPanelSettingsOutlined'
import FlagOutlined from '@mui/icons-material/FlagOutlined'
import FormatListBulleted from '@mui/icons-material/FormatListBulleted'
import InboxOutlined from '@mui/icons-material/InboxOutlined'
import HistoryOutlined from '@mui/icons-material/HistoryOutlined'
import SettingsOutlined from '@mui/icons-material/SettingsOutlined'
import TableRowsOutlined from '@mui/icons-material/TableRowsOutlined'
import UnfoldMore from '@mui/icons-material/UnfoldMore'
import ViewKanbanOutlined from '@mui/icons-material/ViewKanbanOutlined'
import {
  Alert,
  Badge,
  Box,
  Button,
  ButtonBase,
  Divider,
  Link,
  List,
  ListItemButton,
  ListItemIcon,
  ListItemText,
  Menu,
  MenuItem,
  Tooltip,
  Typography,
  useMediaQuery,
} from '@mui/material'
import { useState, type ElementType } from 'react'
import { Link as RouterLink, Outlet, useLocation, useMatch, useNavigate } from 'react-router'
import {
  listPolling,
  useListProjectsQuery,
  useListTicketsQuery,
  useLogoutMutation,
  useMeQuery,
  type ListTicketsApiArg,
} from '../api/api'
import { baseApi } from '../api/baseApi'
import { Logo } from '../components/Logo'
import { projectKeyOf } from '../components/ticketMeta'
import { UserAvatar } from '../components/UserLabel'
import { useOnline } from '../components/useOnline'
import { useShortcut } from '../components/useShortcut'
import { ChangePasswordDialog } from '../features/auth/ChangePasswordDialog'
import { CreateTicketDialog } from '../features/tickets/CreateTicketDialog'
import { useAppDispatch } from './hooks'

const SIDEBAR_WIDTH = 220
// Below this window width the sidebar shrinks to icons, so the six board lanes keep their width.
const COMPACT_QUERY = '(max-width: 1399.95px)'

const WAITING_STATUSES: NonNullable<ListTicketsApiArg['status']> = [
  'DRAFT', 'ANALYSIS', 'IN_PROGRESS', 'REVIEW',
]
const WAITING_FILTER = new URLSearchParams([
  ['assignee', 'me'],
  ...WAITING_STATUSES.map((status) => ['status', status]),
])

const PROJECT_PAGES: { label: string; path: string; Icon: ElementType }[] = [
  { label: 'Board', path: 'board', Icon: ViewKanbanOutlined },
  { label: 'Backlog', path: 'backlog', Icon: FormatListBulleted },
  { label: 'Epics', path: 'epics', Icon: FlagOutlined },
  { label: 'Tickets', path: 'tickets', Icon: TableRowsOutlined },
  { label: 'Activity', path: 'activity', Icon: HistoryOutlined },
  { label: 'Settings', path: 'settings', Icon: SettingsOutlined },
]

/** Sidebar with project navigation, and the page in the remaining space. */
export function AppLayout() {
  const online = useOnline()
  // The board fills the window and scrolls inside its lanes, so the page itself must not scroll.
  const board = useMatch('/p/:key/board') !== null
  return (
    <Box sx={{ display: 'flex', height: '100dvh' }}>
      <Sidebar />
      <Box
        component="main"
        sx={{
          flex: 1,
          minWidth: 0,
          display: 'flex',
          flexDirection: 'column',
          // Both axes: with only one hidden, the browser computes the other as auto.
          overflow: board ? 'hidden' : undefined,
          overflowY: board ? undefined : 'auto',
        }}
      >
        {!online && (
          <Alert severity="warning" sx={{ borderRadius: 0 }}>
            You are offline. Changes cannot be saved until the connection is back.
          </Alert>
        )}
        <Box
          sx={{
            // The board is capped at the window height; other pages grow with their content
            // so that <main> scrolls (with a cap, flex items such as backlog sections shrink and clip).
            flex: board ? '1 1 0' : '1 0 auto',
            minHeight: board ? 0 : undefined,
            display: 'flex',
            flexDirection: 'column',
            width: '100%',
            maxWidth: board ? 'none' : 1200,
            mx: 'auto',
            px: board ? 3 : 4,
            py: 3,
          }}
        >
          <Outlet />
        </Box>
      </Box>
    </Box>
  )
}

/** The current project: from a project page or from the key of an open ticket. */
function useCurrentProjectKey(): string | undefined {
  const projectKey = useMatch('/p/:key/*')?.params.key
  const ticketKey = useMatch('/t/:ticketKey')?.params.ticketKey
  return projectKey ?? (ticketKey ? projectKeyOf(ticketKey) : undefined)
}

function Sidebar() {
  const { data: me } = useMeQuery()
  const current = useCurrentProjectKey()
  const page = useMatch('/p/:key/:page/*')?.params.page
  const admin = useMatch('/admin/*') !== null
  const [creating, setCreating] = useState(false)
  const compact = useMediaQuery(COMPACT_QUERY)
  const navigate = useNavigate()
  const location = useLocation()

  useShortcut('c', () => setCreating(current !== undefined))
  useShortcut('/', () => {
    if (current) {
      // On the Tickets tab already, keep its filters.
      const search = page === 'tickets' ? location.search : ''
      navigate({ pathname: `/p/${current}/tickets`, search }, { state: { focusSearch: true } })
    } else if (location.pathname === '/') {
      navigate({ search: location.search }, { state: { focusSearch: true } })
    }
  })

  return (
    <Box
      component="nav"
      aria-label="Main"
      sx={{
        width: compact ? 64 : SIDEBAR_WIDTH,
        flexShrink: 0,
        display: 'flex',
        flexDirection: 'column',
        gap: 2,
        px: compact ? 1 : 1.5,
        py: 2,
        bgcolor: 'grey.50',
        borderRight: 1,
        borderColor: 'divider',
      }}
    >
      <Link
        component={RouterLink}
        to="/"
        underline="none"
        color="text.primary"
        aria-label={compact ? 'Tsumiki' : undefined}
        sx={{
          display: 'flex',
          alignItems: 'center',
          justifyContent: compact ? 'center' : 'flex-start',
          gap: 1,
          px: compact ? 0 : 1,
          fontWeight: 650,
          fontSize: 16,
        }}
      >
        <Logo />
        {!compact && 'Tsumiki'}
      </Link>
      <ProjectSwitcher current={current} compact={compact} />
      {current && (
        <>
          {compact ? (
            <Tooltip title="Create ticket (C)" placement="right">
              <Button
                variant="contained"
                aria-label="Create ticket"
                onClick={() => setCreating(true)}
                sx={{ minWidth: 0, px: 0 }}
              >
                <Add fontSize="small" />
              </Button>
            </Tooltip>
          ) : (
            <Tooltip title="Create ticket (C)" placement="right" describeChild>
              <Button variant="contained" startIcon={<Add />} onClick={() => setCreating(true)}>
                Create ticket
              </Button>
            </Tooltip>
          )}
          <List dense disablePadding sx={{ display: 'grid', gap: 0.25 }}>
            <WaitingForMe projectKey={current} compact={compact} />
            {PROJECT_PAGES.map(({ label, path, Icon }) => (
              <NavItem
                key={path}
                label={label}
                to={`/p/${current}/${path}`}
                Icon={Icon}
                selected={page === path}
                compact={compact}
              />
            ))}
          </List>
        </>
      )}
      <Box sx={{ flex: 1 }} />
      {me?.admin && (
        <List dense disablePadding>
          <NavItem
            label="Admin"
            to="/admin/users"
            Icon={AdminPanelSettingsOutlined}
            selected={admin}
            compact={compact}
          />
        </List>
      )}
      <UserMenu compact={compact} />
      {creating && current && (
        <CreateTicketDialog projectKey={current} onClose={() => setCreating(false)} />
      )}
    </Box>
  )
}

function WaitingForMe({ projectKey, compact }: { projectKey: string; compact: boolean }) {
  const { currentData } = useListTicketsQuery(
    { key: projectKey, assignee: 'me', status: WAITING_STATUSES, size: 1 },
    listPolling,
  )

  return (
    <NavItem
      label="Waiting for me"
      to={`/p/${projectKey}/tickets?${WAITING_FILTER}`}
      Icon={InboxOutlined}
      selected={false}
      compact={compact}
      count={currentData?.total ?? 0}
    />
  )
}

type NavItemProps = {
  label: string
  to: string
  Icon: ElementType
  selected: boolean
  compact: boolean
  count?: number
}

function NavItem({ label, to, Icon, selected, compact, count = 0 }: NavItemProps) {
  const icon = <Icon sx={{ fontSize: compact ? 20 : 18 }} />
  const accessibleLabel = count > 0 ? `${label} (${count})` : label
  return (
    <Tooltip title={compact ? accessibleLabel : ''} placement="right">
      <ListItemButton
        component={RouterLink}
        to={to}
        selected={selected}
        aria-current={selected ? 'page' : undefined}
        aria-label={compact || count > 0 ? accessibleLabel : undefined}
        sx={{ py: compact ? 0.75 : 0.5, px: 1, justifyContent: compact ? 'center' : undefined }}
      >
        <ListItemIcon
          sx={{
            minWidth: compact ? 0 : 30,
            color: selected ? 'primary.main' : 'text.secondary',
          }}
        >
          {compact && count > 0 ? (
            <Badge badgeContent={count} color="primary" aria-hidden="true">
              {icon}
            </Badge>
          ) : icon}
        </ListItemIcon>
        {!compact && (
          <ListItemText
            primary={label}
            slotProps={{ primary: { sx: { fontWeight: selected ? 600 : 500 } } }}
          />
        )}
        {!compact && count > 0 && (
          <Typography variant="caption" color="textSecondary" aria-hidden="true">
            {count}
          </Typography>
        )}
      </ListItemButton>
    </Tooltip>
  )
}

function ProjectSwitcher({ current, compact }: { current?: string; compact: boolean }) {
  const { data: projects } = useListProjectsQuery(undefined, listPolling)
  const [anchor, setAnchor] = useState<HTMLElement | null>(null)
  const navigate = useNavigate()
  const project = projects?.find((p) => p.key === current)

  if (!projects?.length) {
    return null
  }
  function open(key: string) {
    setAnchor(null)
    navigate(`/p/${key}`)
  }
  return (
    <>
      <ButtonBase
        onClick={(e) => setAnchor(e.currentTarget)}
        aria-haspopup="menu"
        aria-label={compact ? (project?.name ?? 'Select project') : undefined}
        sx={{
          justifyContent: compact ? 'center' : 'flex-start',
          gap: 1,
          px: compact ? 0.5 : 1,
          py: 0.75,
          borderRadius: 1.5,
          border: 1,
          borderColor: 'divider',
          bgcolor: 'background.paper',
          textAlign: 'left',
          '&:hover': { borderColor: 'grey.300' },
        }}
      >
        {compact ? (
          <Typography variant="caption" noWrap sx={{ fontWeight: 700, maxWidth: '100%' }}>
            {project?.key ?? '…'}
          </Typography>
        ) : (
          <>
            <Box sx={{ flex: 1, minWidth: 0 }}>
              <Typography noWrap sx={{ fontWeight: 600 }}>
                {project?.name ?? 'Select project'}
              </Typography>
              {project && (
                <Typography variant="caption" color="textSecondary" component="div">
                  {project.key}
                </Typography>
              )}
            </Box>
            <UnfoldMore sx={{ fontSize: 18, color: 'text.secondary' }} />
          </>
        )}
      </ButtonBase>
      <Menu
        anchorEl={anchor}
        open={Boolean(anchor)}
        onClose={() => setAnchor(null)}
        slotProps={{ paper: { sx: { minWidth: SIDEBAR_WIDTH - 24 } } }}
      >
        {projects.map((p) => (
          <MenuItem key={p.key} selected={p.key === current} onClick={() => open(p.key)}>
            <ListItemText primary={p.name} secondary={p.key} />
          </MenuItem>
        ))}
        <Divider />
        <MenuItem component={RouterLink} to="/" onClick={() => setAnchor(null)}>
          All projects
        </MenuItem>
      </Menu>
    </>
  )
}

function UserMenu({ compact }: { compact: boolean }) {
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
      <ButtonBase
        aria-label="User menu"
        onClick={(e) => setAnchor(e.currentTarget)}
        sx={{
          justifyContent: compact ? 'center' : 'flex-start',
          gap: 1,
          px: 1,
          py: 0.75,
          borderRadius: 1.5,
          '&:hover': { bgcolor: 'action.hover' },
        }}
      >
        {me && <UserAvatar user={me} size={24} />}
        {!compact && (
          <Typography noWrap sx={{ fontWeight: 500 }}>
            {me?.name}
          </Typography>
        )}
      </ButtonBase>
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
        <MenuItem onClick={signOut}>Sign out</MenuItem>
      </Menu>
      {changingPassword && <ChangePasswordDialog onClose={() => setChangingPassword(false)} />}
    </>
  )
}
