import PersonRemoveOutlined from '@mui/icons-material/PersonRemoveOutlined'
import {
  Box,
  Button,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogContentText,
  DialogTitle,
  IconButton,
  List,
  ListItem,
  MenuItem,
  Paper,
  Stack,
  TextField,
  Tooltip,
  Typography,
} from '@mui/material'
import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import {
  problemOf,
  useAddMemberMutation,
  useDeleteProjectMutation,
  useListMembersQuery,
  useListUsersQuery,
  useMeQuery,
  useRemoveMemberMutation,
  useUpdateProjectMutation,
  type ProjectView,
} from '../../api/api'
import { ErrorAlert } from '../../components/ErrorAlert'
import { LoadingSkeleton } from '../../components/LoadingSkeleton'
import { PageHeader } from '../../components/PageHeader'
import { UserLabel } from '../../components/UserLabel'
import { GithubRepositories } from './GithubRepositories'

/** Project name and description, members, and (for admins) GitHub repositories and deleting
 * the project. */
export function SettingsTab({ project }: { project: ProjectView }) {
  const { data: me } = useMeQuery()
  return (
    <Stack spacing={5} sx={{ maxWidth: 720 }}>
      <PageHeader title="Settings" />
      <ProjectForm project={project} />
      <Members projectKey={project.key} />
      {me?.admin && <GithubRepositories projectKey={project.key} />}
      {me?.admin && <DeleteProject projectKey={project.key} />}
    </Stack>
  )
}

function ProjectForm({ project }: { project: ProjectView }) {
  const [name, setName] = useState(project.name)
  const [description, setDescription] = useState(project.description)
  const [updateProject, { isLoading, error }] = useUpdateProjectMutation()
  const fieldErrors = problemOf(error)?.errors ?? {}
  const changed = name !== project.name || description !== project.description

  function submit(event: FormEvent) {
    event.preventDefault()
    updateProject({
      key: project.key,
      updateProjectCommand: { name: name.trim(), description: description.trim() },
    })
  }

  return (
    <section>
      <Typography variant="h2" sx={{ mb: 2 }}>
        Project
      </Typography>
      <Stack component="form" onSubmit={submit} noValidate spacing={2}>
        {error && !Object.keys(fieldErrors).length && <ErrorAlert error={error} />}
        <TextField
          label="Name"
          value={name}
          onChange={(e) => setName(e.target.value)}
          error={!name.trim() || Boolean(fieldErrors.name)}
          helperText={name.trim() ? fieldErrors.name : 'Name is required'}
          required
        />
        <TextField
          label="Description"
          value={description}
          onChange={(e) => setDescription(e.target.value)}
          error={Boolean(fieldErrors.description)}
          helperText={fieldErrors.description}
          multiline
          minRows={2}
        />
        <Box>
          <Button
            type="submit"
            variant="contained"
            loading={isLoading}
            disabled={!changed || !name.trim()}
          >
            Save
          </Button>
        </Box>
      </Stack>
    </section>
  )
}

function Members({ projectKey }: { projectKey: string }) {
  const { data: members, error } = useListMembersQuery({ key: projectKey })
  const { data: users = [] } = useListUsersQuery({})
  const [selected, setSelected] = useState('')
  const [addMember, add] = useAddMemberMutation()
  const [removeMember, remove] = useRemoveMemberMutation()

  const candidates = users.filter((u) => !members?.some((m) => m.id === u.id))

  async function submit(event: FormEvent) {
    event.preventDefault()
    remove.reset()
    const result = await addMember({ key: projectKey, userId: Number(selected) })
    if (!result.error) {
      setSelected('')
    }
  }

  return (
    <section>
      <Typography variant="h2" sx={{ mb: 2 }}>
        Members
      </Typography>
      {error ? (
        <ErrorAlert error={error} />
      ) : !members ? (
        <LoadingSkeleton />
      ) : (
        <Stack spacing={2}>
          <ErrorAlert error={remove.error ?? add.error} />
          {members.length === 0 ? (
            <Typography color="textSecondary">No members yet.</Typography>
          ) : (
            <Paper>
              <List disablePadding>
                {members.map((m) => (
                  <ListItem
                    key={m.id}
                    divider
                    secondaryAction={
                      <Tooltip title="Remove member">
                        <IconButton
                          aria-label={`Remove ${m.login}`}
                          onClick={() => {
                            add.reset()
                            removeMember({ key: projectKey, userId: m.id })
                          }}
                        >
                          <PersonRemoveOutlined />
                        </IconButton>
                      </Tooltip>
                    }
                    sx={{ gap: 1.5 }}
                  >
                    <UserLabel user={m} />
                    <Typography color="textSecondary">{m.login}</Typography>
                    {!m.active && <Chip label="Deactivated" size="small" />}
                  </ListItem>
                ))}
              </List>
            </Paper>
          )}
          <Stack component="form" onSubmit={submit} direction="row" spacing={2}>
            <TextField
              select
              label="Add member"
              value={selected}
              onChange={(e) => setSelected(e.target.value)}
              disabled={!candidates.length}
              sx={{ minWidth: 280 }}
            >
              {candidates.map((u) => (
                <MenuItem key={u.id} value={String(u.id)}>
                  <UserLabel user={u} />
                </MenuItem>
              ))}
            </TextField>
            <Button type="submit" variant="outlined" disabled={!selected} loading={add.isLoading}>
              Add
            </Button>
          </Stack>
        </Stack>
      )}
    </section>
  )
}

function DeleteProject({ projectKey }: { projectKey: string }) {
  const [open, setOpen] = useState(false)
  const [typed, setTyped] = useState('')
  const [deleteProject, { isLoading, error }] = useDeleteProjectMutation()
  const navigate = useNavigate()

  async function submit(event: FormEvent) {
    event.preventDefault()
    const result = await deleteProject({ key: projectKey })
    if (!result.error) {
      navigate('/')
    }
  }

  return (
    <section>
      <Typography variant="h2" sx={{ mb: 1 }}>
        Delete project
      </Typography>
      <Typography color="textSecondary" sx={{ mb: 2 }}>
        Deletes the project with all its tickets, comments and sprints. This cannot be undone.
      </Typography>
      <Box>
        <Button variant="outlined" color="error" onClick={() => setOpen(true)}>
          Delete project
        </Button>
      </Box>
      <Dialog open={open} onClose={() => setOpen(false)} maxWidth="xs" fullWidth>
        <form onSubmit={submit}>
          <DialogTitle>Delete project {projectKey}?</DialogTitle>
          <DialogContent>
            <Stack spacing={2}>
              <ErrorAlert error={error} />
              <DialogContentText>
                All tickets, comments and sprints of the project are deleted. Type the project key{' '}
                <strong>{projectKey}</strong> to confirm.
              </DialogContentText>
              <TextField
                label="Project key"
                value={typed}
                onChange={(e) => setTyped(e.target.value)}
                autoFocus
              />
            </Stack>
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setOpen(false)}>Cancel</Button>
            <Button
              type="submit"
              variant="contained"
              color="error"
              disabled={typed !== projectKey}
              loading={isLoading}
            >
              Delete
            </Button>
          </DialogActions>
        </form>
      </Dialog>
    </section>
  )
}
