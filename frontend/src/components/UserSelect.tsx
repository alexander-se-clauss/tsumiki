import { MenuItem, TextField } from '@mui/material'
import { useListMembersQuery } from '../api/api'
import { UserLabel } from './UserLabel'

type Props = {
  projectKey: string
  value: number | null
  onChange: (userId: number | null) => void
  label?: string
  disabled?: boolean
}

/** Select among the project's members, with "Unassigned". */
export function UserSelect({ projectKey, value, onChange, label = 'Assignee', disabled }: Props) {
  const { data: members = [] } = useListMembersQuery({ key: projectKey })
  // Keep the value renderable until the members have loaded.
  const selected = members.some((m) => m.id === value) ? String(value) : ''
  return (
    <TextField
      select
      label={label}
      value={selected}
      disabled={disabled}
      onChange={(e) => onChange(e.target.value ? Number(e.target.value) : null)}
      slotProps={{ select: { displayEmpty: true }, inputLabel: { shrink: true } }}
      fullWidth
    >
      <MenuItem value="">
        <UserLabel user={null} />
      </MenuItem>
      {members
        .filter((m) => m.active || m.id === value)
        .map((m) => (
          <MenuItem key={m.id} value={String(m.id)}>
            <UserLabel user={m} />
          </MenuItem>
        ))}
    </TextField>
  )
}
