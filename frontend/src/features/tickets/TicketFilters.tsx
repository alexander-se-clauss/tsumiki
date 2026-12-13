import {
  Box,
  Checkbox,
  InputAdornment,
  ListItemText,
  MenuItem,
  Select,
  Stack,
  TextField,
  Tooltip,
} from '@mui/material'
import Search from '@mui/icons-material/Search'
import { useEffect, useEffectEvent, useRef, useState, type ReactNode } from 'react'
import { useLocation, useSearchParams } from 'react-router'
import { useListEpicsQuery, useListMembersQuery } from '../../api/api'
import { label, STATUSES, TYPES } from '../../components/ticketMeta'
import { useSetFilter } from './useSetFilter'

const SEARCH_DEBOUNCE_MS = 300

/** Filter bar of the tickets table. The filters live in the URL query; changing one resets the page. */
export function TicketFilters({
  projectKey,
  onSearchEnter,
}: {
  projectKey: string
  onSearchEnter: (q: string) => void
}) {
  const [params] = useSearchParams()
  const setFilter = useSetFilter()

  const statuses = params.getAll('status')
  return (
    <Stack direction="row" spacing={1} sx={{ flexWrap: 'wrap', rowGap: 1 }}>
      <SearchFilter onEnter={onSearchEnter} />
      <FilterSelect
        label="Type"
        value={params.get('type') ?? ''}
        onChange={(v) => setFilter('type', [v])}
        options={TYPES.map((t) => [t, label(t)])}
      />
      <LabelledSelect
        label="Status"
        value={statuses}
        multiple
        onChange={(v) => setFilter('status', v as string[])}
        text={statuses.length ? statuses.map(label).join(', ') : 'Any'}
      >
        {STATUSES.map((s) => (
          <MenuItem key={s} value={s} dense>
            <Checkbox size="small" checked={statuses.includes(s)} sx={{ p: 0, mr: 1 }} />
            <ListItemText primary={label(s)} />
          </MenuItem>
        ))}
      </LabelledSelect>
      <AssigneeFilter projectKey={projectKey} />
      <EpicFilter projectKey={projectKey} />
    </Stack>
  )
}

/** Text search, written to the URL query parameter `q` after a short pause in typing or on Enter.
 * Focuses itself when navigated to with the `focusSearch` state (the `/` shortcut). */
export function SearchFilter({ onEnter }: { onEnter?: (q: string) => void }) {
  const [params] = useSearchParams()
  const setFilter = useSetFilter()
  const [search, setSearch] = useState(params.get('q') ?? '')
  const input = useRef<HTMLInputElement>(null)
  const location = useLocation()

  function applySearch() {
    if (search.trim() !== (params.get('q') ?? '')) {
      setFilter('q', [search.trim()])
    }
  }
  // An effect event sees the latest URL when the timer fires, not the one from when typing started.
  const applySearchLater = useEffectEvent(applySearch)
  useEffect(() => {
    const timer = window.setTimeout(applySearchLater, SEARCH_DEBOUNCE_MS)
    return () => window.clearTimeout(timer)
  }, [search])
  useEffect(() => {
    if ((location.state as { focusSearch?: boolean } | null)?.focusSearch) {
      input.current?.focus()
    }
  }, [location])

  return (
    <Tooltip title="Search (/)" describeChild>
      <TextField
        placeholder="Search"
        value={search}
        onChange={(e) => setSearch(e.target.value)}
        onKeyDown={(e) => {
          if (e.key === 'Enter') {
            applySearch()
            onEnter?.(search.trim())
          }
        }}
        inputRef={input}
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
        sx={{ width: 220 }}
      />
    </Tooltip>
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
  const text = value === '' ? 'Any' : (options.find(([v]) => v === value)?.[1] ?? value)
  return (
    <LabelledSelect label={label} value={value} onChange={(v) => onChange(v as string)} text={text}>
      <MenuItem value="">Any</MenuItem>
      {!known && <MenuItem value={value}>{value}</MenuItem>}
      {options.map(([v, text]) => (
        <MenuItem key={v} value={v}>
          {text}
        </MenuItem>
      ))}
    </LabelledSelect>
  )
}

type LabelledSelectProps = {
  label: string
  value: string | string[]
  multiple?: boolean
  onChange: (value: string | string[]) => void
  text: string
  children: ReactNode
}

/** A compact toolbar select that shows its label inline: "Assignee: Any". */
function LabelledSelect({ label, value, multiple, onChange, text, children }: LabelledSelectProps) {
  return (
    <Select
      inputProps={{ 'aria-label': label }}
      value={value}
      multiple={multiple}
      displayEmpty
      onChange={(e) => onChange(e.target.value)}
      renderValue={() => (
        <>
          <Box component="span" sx={{ color: 'text.secondary' }}>
            {label}:
          </Box>{' '}
          {text}
        </>
      )}
      sx={{ maxWidth: 240 }}
    >
      {children}
    </Select>
  )
}
