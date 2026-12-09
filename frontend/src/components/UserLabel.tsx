import SmartToy from '@mui/icons-material/SmartToy'
import { Avatar, Stack, Typography } from '@mui/material'
import type { UserRef } from '../api/api'

type User = Pick<UserRef, 'name' | 'type'>

/** Initials avatar; agents get a robot icon instead. */
export function UserAvatar({ user, size = 22 }: { user: User; size?: number }) {
  return (
    <Avatar
      sx={{
        width: size,
        height: size,
        fontSize: size * 0.45,
        fontWeight: 600,
        bgcolor: 'grey.200',
        color: 'text.secondary',
      }}
    >
      {user.type === 'AGENT' ? (
        <SmartToy sx={{ fontSize: size * 0.62 }} aria-label="Agent" />
      ) : (
        initials(user.name)
      )}
    </Avatar>
  )
}

export function UserLabel({ user }: { user: User | null }) {
  if (!user) {
    return (
      <Typography component="span" color="text.secondary" sx={{ fontSize: 'inherit' }}>
        Unassigned
      </Typography>
    )
  }
  return (
    <Stack direction="row" spacing={1} sx={{ alignItems: 'center', minWidth: 0 }}>
      <UserAvatar user={user} />
      <Typography component="span" noWrap sx={{ fontSize: 'inherit' }}>
        {user.name}
      </Typography>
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
