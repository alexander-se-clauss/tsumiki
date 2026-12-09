import { Box } from '@mui/material'

/** Three stacked wooden blocks, the meaning of "tsumiki". */
export function Logo({ size = 22 }: { size?: number }) {
  return (
    <Box
      component="svg"
      viewBox="0 0 24 24"
      aria-hidden
      sx={{ width: size, height: size, flexShrink: 0 }}
    >
      <rect x="2" y="14" width="9" height="8" rx="1.5" fill="#1c1b1a" />
      <rect x="13" y="14" width="9" height="8" rx="1.5" fill="#1c1b1a" />
      <rect
        x="7.5"
        y="3"
        width="9"
        height="9"
        rx="1.5"
        fill="#e0452b"
        transform="rotate(8 12 7.5)"
      />
    </Box>
  )
}
