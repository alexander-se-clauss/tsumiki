import SmartToy from '@mui/icons-material/SmartToy'
import { Avatar, Stack, Typography } from '@mui/material'
import type { UserRef } from '../api/api'

type User = Pick<UserRef, 'name' | 'type'>

/** Initials avatar; agents get a robot icon instead. */
export function UserAvatar({ user }: { user: User }) {
  return (
    <Avatar sx={{ width: 22, height: 22, fontSize: '0.6875rem', bgcolor: 'grey.400' }}>
      {user.type === 'AGENT' ? (
        <SmartToy sx={{ fontSize: 14 }} aria-label="Agent" />
      ) : (
        initials(user.name)
      )}
    </Avatar>
  )
}

export function UserLabel({ user }: { user: User | null }) {
  if (!user) {
    return <Typography color="text.secondary">Unassigned</Typography>
  }
  return (
    <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
      <UserAvatar user={user} />
      <Typography component="span">{user.name}</Typography>
    </Stack>
  )
}

function initials(name: string): string {
  return name
    .split(/\s+/)
    .slice(0, 2)
    .map((part) => part.charAt(0).toUpperCase())
    .join('')
}
