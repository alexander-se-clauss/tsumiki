import { Button, Dialog, DialogActions, DialogContent, DialogTitle } from '@mui/material'
import type { FormEvent, ReactNode } from 'react'

type Props = {
  open: boolean
  title: string
  children: ReactNode
  confirmLabel?: string
  /** Destructive actions (the default) get a red confirm button. */
  color?: 'error' | 'primary'
  busy?: boolean
  onConfirm: () => void
  onClose: () => void
}

export function ConfirmDialog({
  open,
  title,
  children,
  confirmLabel = 'Confirm',
  color = 'error',
  busy = false,
  onConfirm,
  onClose,
}: Props) {
  function submit(event: FormEvent) {
    event.preventDefault()
    onConfirm()
  }

  // The confirm button has the focus, so Enter confirms and Esc cancels.
  return (
    <Dialog open={open} onClose={onClose} maxWidth="xs" fullWidth>
      <form onSubmit={submit}>
        <DialogTitle>{title}</DialogTitle>
        <DialogContent>{children}</DialogContent>
        <DialogActions>
          <Button onClick={onClose}>Cancel</Button>
          <Button type="submit" variant="contained" color={color} loading={busy} autoFocus>
            {confirmLabel}
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}
