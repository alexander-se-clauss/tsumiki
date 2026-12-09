import { Box, Stack, Typography } from '@mui/material'
import type { ReactNode } from 'react'

type Props = {
  title?: ReactNode
  /** Short facts after the title, e.g. dates or counts. */
  meta?: ReactNode
  /** Filters or other controls, between the title and the actions. */
  children?: ReactNode
  actions?: ReactNode
}

/**
 * The toolbar of a page. With a title: title, meta and actions on one row, controls below it.
 * Without a title: controls on the left, actions on the right.
 */
export function PageHeader({ title, meta, children, actions }: Props) {
  const actionsBox = actions && (
    <Stack direction="row" spacing={1} sx={{ flexShrink: 0, ml: 'auto' }}>
      {actions}
    </Stack>
  )
  const controls = children && (
    <Stack direction="row" useFlexGap sx={{ alignItems: 'center', gap: 1, flexWrap: 'wrap' }}>
      {children}
    </Stack>
  )
  if (!title) {
    return (
      <Stack direction="row" useFlexGap sx={{ alignItems: 'center', gap: 2, mb: 2.5 }}>
        {controls}
        {actionsBox}
      </Stack>
    )
  }
  return (
    <Stack useFlexGap sx={{ gap: 1.5, mb: 2.5 }}>
      <Stack direction="row" sx={{ alignItems: 'center', gap: 2, minHeight: 34 }}>
        <Stack direction="row" sx={{ alignItems: 'baseline', gap: 1.5, minWidth: 0, flex: 1 }}>
          <Typography variant="h1" noWrap sx={{ flexShrink: 0 }}>
            {title}
          </Typography>
          {meta && (
            <Box sx={{ minWidth: 0, color: 'text.secondary', typography: 'body2' }}>{meta}</Box>
          )}
        </Stack>
        {actionsBox}
      </Stack>
      {controls}
    </Stack>
  )
}
