import { Checkbox, InputAdornment, ListItemText, MenuItem, Stack, TextField } from '@mui/material'
import Search from '@mui/icons-material/Search'
import { useEffect, useEffectEvent, useState } from 'react'
import { useSearchParams } from 'react-router'
import { useListEpicsQuery, useListMembersQuery } from '../../api/api'
import { label, STATUSES, TYPES } from '../../components/ticketMeta'

const SEARCH_DEBOUNCE_MS = 300

/** Filter bar of the tickets table. The filters live in the URL query; changing one resets the page. */
export function TicketFilters({ projectKey }: { projectKey: string }) {
  const [params, setParams] = useSearchParams()
  const { data: members = [] } = useListMembersQuery({ key: projectKey })
  const { data: epics = [] } = useListEpicsQuery({ key: projectKey })
  const [search, setSearch] = useState(params.get('q') ?? '')

  function setFilter(name: string, values: string[]) {
    const next = new URLSearchParams(params)
    next.delete(name)
    next.delete('page')
    values.filter(Boolean).forEach((v) => next.append(name, v))
    setParams(next)
  }

  // An effect event sees the latest URL when the timer fires, not the one from when typing started.
  const applySearch = useEffectEvent(() => {
    if (search.trim() !== (params.get('q') ?? '')) {
      setFilter('q', [search.trim()])
    }
  })
  useEffect(() => {
    const timer = window.setTimeout(applySearch, SEARCH_DEBOUNCE_MS)
    return () => window.clearTimeout(timer)
  }, [search])

  const statuses = params.getAll('status')
  return (
    <Stack direction="row" spacing={1.5} sx={{ mb: 2, flexWrap: 'wrap', rowGap: 1.5 }}>
      <TextField
        placeholder="Search"
        value={search}
        onChange={(e) => setSearch(e.target.value)}
        slotProps={{
          htmlInput: { 'aria-label': 'Search' },
          input: {
            startAdornment: (
              <InputAdornment position="start">
                <Search fontSize="small" />
              </InputAdornment>
            ),
          },
        }}
        sx={{ width: 240 }}
      />
      <FilterSelect
        label="Type"
        value={params.get('type') ?? ''}
        onChange={(v) => setFilter('type', [v])}
        options={TYPES.map((t) => [t, label(t)])}
      />
      <TextField
        select
        label="Status"
        value={statuses}
        // A multiple select yields an array, typed as string by TextField.
        onChange={(e) => setFilter('status', e.target.value as unknown as string[])}
        slotProps={{
          select: {
            multiple: true,
            displayEmpty: true,
            renderValue: (selected) =>
              (selected as string[]).length ? (selected as string[]).map(label).join(', ') : 'Any',
          },
          inputLabel: { shrink: true },
        }}
        sx={{ width: 200 }}
      >
        {STATUSES.map((s) => (
          <MenuItem key={s} value={s} dense>
            <Checkbox size="small" checked={statuses.includes(s)} sx={{ p: 0, mr: 1 }} />
            <ListItemText primary={label(s)} />
          </MenuItem>
        ))}
      </TextField>
      <FilterSelect
        label="Assignee"
        value={params.get('assignee') ?? ''}
        onChange={(v) => setFilter('assignee', [v])}
        options={[
          ['me', 'Me'],
          ['none', 'Unassigned'],
          ...members.map((m): [string, string] => [String(m.id), m.name]),
        ]}
      />
      <FilterSelect
        label="Epic"
        value={params.get('epic') ?? ''}
        onChange={(v) => setFilter('epic', [v])}
        options={[
          ['none', 'No epic'],
          ...epics.map((e): [string, string] => [e.key, `${e.key} ${e.title}`]),
        ]}
      />
    </Stack>
  )
}

type FilterSelectProps = {
  label: string
  value: string
  onChange: (value: string) => void
  options: [value: string, label: string][]
}

function FilterSelect({ label, value, onChange, options }: FilterSelectProps) {
  // Keep an unknown URL value renderable (for example an epic that no longer exists).
  const known = value === '' || options.some(([v]) => v === value)
  return (
    <TextField
      select
      label={label}
      value={value}
      onChange={(e) => onChange(e.target.value)}
      slotProps={{ select: { displayEmpty: true }, inputLabel: { shrink: true } }}
      sx={{ width: 160 }}
    >
      <MenuItem value="">Any</MenuItem>
      {!known && <MenuItem value={value}>{value}</MenuItem>}
      {options.map(([v, text]) => (
        <MenuItem key={v} value={v}>
          {text}
        </MenuItem>
      ))}
    </TextField>
  )
}
