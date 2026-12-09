import Person from '@mui/icons-material/Person'
import SmartToy from '@mui/icons-material/SmartToy'
import {
  Button,
  Paper,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material'
import { useState } from 'react'
import { useListUsersQuery, useMeQuery, type UserView } from '../../api/api'
import { ErrorAlert } from '../../components/ErrorAlert'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'
import { NotFoundPage } from '../../components/NotFoundPage'
import { PageHeader } from '../../components/PageHeader'
import { useDocumentTitle } from '../../components/useDocumentTitle'
import { TokensDialog } from './TokensDialog'
import { CreateUserDialog, EditUserDialog } from './UserDialogs'

/** User administration; for anyone but admins the page does not exist. */
export function UsersPage() {
  useDocumentTitle('Users')
  const { data: me } = useMeQuery()
  return me?.admin ? <Users /> : <NotFoundPage />
}

function Users() {
  const { data: users, error } = useListUsersQuery({ includeInactive: true })
  const [creating, setCreating] = useState(false)
  const [editing, setEditing] = useState<UserView | null>(null)
  const [tokensOf, setTokensOf] = useState<UserView | null>(null)

  return (
    <>
      <PageHeader
        title="Users"
        actions={
          <Button variant="contained" onClick={() => setCreating(true)}>
            Create user
          </Button>
        }
      />
      {error ? (
        <ErrorAlert error={error} />
      ) : !users ? (
        <LoadingSkeleton rows={4} />
      ) : (
        <TableContainer component={Paper}>
          <Table>
            <TableHead>
              <TableRow>
                <TableCell>Login</TableCell>
                <TableCell>Name</TableCell>
                <TableCell>Type</TableCell>
                <TableCell>Admin</TableCell>
                <TableCell>Active</TableCell>
                <TableCell />
              </TableRow>
            </TableHead>
            <TableBody>
              {users.map((u) => (
                <TableRow key={u.id}>
                  <TableCell>{u.login}</TableCell>
                  <TableCell>{u.name}</TableCell>
                  <TableCell>
                    <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
                      {u.type === 'AGENT' ? (
                        <SmartToy fontSize="small" color="action" />
                      ) : (
                        <Person fontSize="small" color="action" />
                      )}
                      <span>{u.type === 'AGENT' ? 'Agent' : 'Human'}</span>
                    </Stack>
                  </TableCell>
                  <TableCell>{u.admin ? 'Yes' : 'No'}</TableCell>
                  <TableCell>
                    {u.active ? 'Yes' : <Typography color="text.secondary">No</Typography>}
                  </TableCell>
                  <TableCell align="right" sx={{ whiteSpace: 'nowrap' }}>
                    <Button
                      size="small"
                      aria-label={`Edit ${u.login}`}
                      onClick={() => setEditing(u)}
                    >
                      Edit
                    </Button>
                    <Button
                      size="small"
                      aria-label={`Tokens of ${u.login}`}
                      onClick={() => setTokensOf(u)}
                    >
                      Tokens
                    </Button>
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      )}
      {creating && <CreateUserDialog onClose={() => setCreating(false)} />}
      {editing && <EditUserDialog user={editing} onClose={() => setEditing(null)} />}
      {tokensOf && <TokensDialog user={tokensOf} onClose={() => setTokensOf(null)} />}
    </>
  )
}
