import { MenuItem, TextField } from '@mui/material'
import { useListEpicsQuery } from '../../api/api'

type Props = {
  projectKey: string
  value: string | null
  onChange: (epicKey: string | null) => void
  disabled?: boolean
}

/** Select among the project's epics, with "No epic". */
export function EpicSelect({ projectKey, value, onChange, disabled }: Props) {
  const { data: epics = [] } = useListEpicsQuery({ key: projectKey })
  // Keep the current epic renderable before the list has loaded.
  const options =
    value && !epics.some((e) => e.key === value) ? [{ key: value, title: '' }, ...epics] : epics
  return (
    <TextField
      select
      label="Epic"
      value={value ?? ''}
      disabled={disabled}
      onChange={(e) => onChange(e.target.value || null)}
      slotProps={{ select: { displayEmpty: true }, inputLabel: { shrink: true } }}
      fullWidth
    >
      <MenuItem value="">No epic</MenuItem>
      {options.map((e) => (
        <MenuItem key={e.key} value={e.key}>
          {e.key} {e.title}
        </MenuItem>
      ))}
    </TextField>
  )
}
