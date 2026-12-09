import { Checkbox, InputAdornment, ListItemText, MenuItem, Stack, TextField } from '@mui/material'
import Search from '@mui/icons-material/Search'
import { useEffect, useEffectEvent, useState } from 'react'
import { useSearchParams } from 'react-router'
import { useListEpicsQuery, useListMembersQuery } from '../../api/api'
import { label, STATUSES, TYPES } from '../../components/ticketMeta'
import { useSetFilter } from './useSetFilter'

const SEARCH_DEBOUNCE_MS = 300

/** Filter bar of the tickets table. The filters live in the URL query; changing one resets the page. */
export function TicketFilters({ projectKey }: { projectKey: string }) {
  const [params] = useSearchParams()
  const setFilter = useSetFilter()

  const statuses = params.getAll('status')
  return (
    <Stack direction="row" spacing={1.5} sx={{ mb: 2, flexWrap: 'wrap', rowGap: 1.5 }}>
      <SearchFilter />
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
      <AssigneeFilter projectKey={projectKey} />
      <EpicFilter projectKey={projectKey} />
    </Stack>
  )
}

/** Text search, written to the URL query parameter `q` after a short pause in typing. */
export function SearchFilter() {
  const [params] = useSearchParams()
  const setFilter = useSetFilter()
  const [search, setSearch] = useState(params.get('q') ?? '')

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

  return (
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
  )
}

export function AssigneeFilter({ projectKey }: { projectKey: string }) {
  const [params] = useSearchParams()
  const setFilter = useSetFilter()
  const { data: members = [] } = useListMembersQuery({ key: projectKey })
  return (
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
  )
}

export function EpicFilter({ projectKey }: { projectKey: string }) {
  const [params] = useSearchParams()
  const setFilter = useSetFilter()
  const { data: epics = [] } = useListEpicsQuery({ key: projectKey })
  return (
    <FilterSelect
      label="Epic"
      value={params.get('epic') ?? ''}
      onChange={(v) => setFilter('epic', [v])}
      options={[
        ['none', 'No epic'],
        ...epics.map((e): [string, string] => [e.key, `${e.key} ${e.title}`]),
      ]}
    />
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
