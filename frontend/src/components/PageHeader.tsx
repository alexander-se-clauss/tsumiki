import { Stack, Typography } from '@mui/material'
import type { ReactNode } from 'react'

type Props = {
  title: ReactNode
  actions?: ReactNode
}

export function PageHeader({ title, actions }: Props) {
  return (
    <Stack direction="row" sx={{ alignItems: 'center', justifyContent: 'space-between', mb: 3 }}>
      <Typography variant="h1">{title}</Typography>
      {actions && (
        <Stack direction="row" spacing={1}>
          {actions}
        </Stack>
      )}
    </Stack>
  )
}
