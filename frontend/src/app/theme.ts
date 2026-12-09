import { alpha, createTheme } from '@mui/material/styles'

// Ink on paper with one vermilion accent (shu-iro), kept rare on purpose.
const ink = '#1c1b1a'
const muted = '#77736d'
const border = '#e7e5e2'
const vermilion = '#e0452b'

export const theme = createTheme({
  palette: {
    mode: 'light',
    primary: { main: vermilion, dark: '#c23a22', contrastText: '#ffffff' },
    background: { default: '#fcfcfb', paper: '#ffffff' },
    text: { primary: ink, secondary: muted },
    success: { main: '#4c9a6a' },
    divider: border,
    action: { hover: 'rgba(28, 27, 26, 0.04)', selected: 'rgba(28, 27, 26, 0.06)' },
    grey: {
      50: '#f7f6f4',
      100: '#f1efec',
      200: '#e7e5e2',
      300: '#d6d3cf',
      400: '#b5b1ab',
      500: '#8f8b85',
    },
  },
  shape: { borderRadius: 8 },
  spacing: 8,
  typography: {
    fontFamily: 'system-ui, -apple-system, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif',
    fontSize: 14,
    h1: { fontSize: '1.25rem', fontWeight: 600, lineHeight: 1.3, letterSpacing: '-0.01em' },
    h2: { fontSize: '0.9375rem', fontWeight: 600, lineHeight: 1.4 },
    h3: { fontSize: '0.875rem', fontWeight: 600, lineHeight: 1.4 },
    subtitle2: { fontSize: '0.8125rem', fontWeight: 600, lineHeight: 1.4 },
    body1: { fontSize: '0.875rem', lineHeight: 1.5 },
    body2: { fontSize: '0.8125rem', lineHeight: 1.45 },
    caption: { fontSize: '0.75rem', lineHeight: 1.4 },
    button: { textTransform: 'none', fontWeight: 500, fontSize: '0.8125rem' },
  },
  components: {
    MuiCssBaseline: {
      styleOverrides: { body: { WebkitFontSmoothing: 'antialiased' } },
    },
    MuiPaper: { defaultProps: { variant: 'outlined' } },
    // Floating surfaces keep a soft shadow, everything else uses borders.
    MuiDialog: { defaultProps: { slotProps: { paper: { variant: 'elevation', elevation: 8 } } } },
    MuiMenu: { defaultProps: { slotProps: { paper: { variant: 'elevation', elevation: 4 } } } },
    MuiPopover: { styleOverrides: { paper: { border: `1px solid ${border}` } } },
    MuiButton: {
      defaultProps: { disableElevation: true, size: 'small' },
      styleOverrides: {
        root: {
          borderRadius: 6,
          paddingInline: 12,
          minHeight: 32,
          // Secondary actions are quiet ink outlines; error buttons keep their colour.
          variants: [
            {
              props: { variant: 'text', color: 'primary' },
              style: { color: ink, '&:hover': { backgroundColor: '#f1efec' } },
            },
            {
              props: { variant: 'outlined', color: 'primary' },
              style: {
                borderColor: border,
                color: ink,
                '&:hover': { borderColor: '#d6d3cf', backgroundColor: '#f7f6f4' },
              },
            },
          ],
        },
      },
    },
    MuiIconButton: { defaultProps: { size: 'small' } },
    MuiTextField: { defaultProps: { size: 'small' } },
    MuiSelect: { defaultProps: { size: 'small' } },
    MuiOutlinedInput: {
      styleOverrides: {
        root: {
          backgroundColor: '#ffffff',
          '& .MuiOutlinedInput-notchedOutline': { borderColor: border },
          '&:hover .MuiOutlinedInput-notchedOutline': { borderColor: '#d6d3cf' },
          '&.Mui-focused:not(.Mui-error) .MuiOutlinedInput-notchedOutline': {
            borderColor: ink,
            borderWidth: 1,
          },
        },
      },
    },
    MuiInputLabel: {
      styleOverrides: {
        root: { '&.Mui-focused:not(.Mui-error)': { color: muted } },
        sizeSmall: { fontSize: '0.8125rem' },
      },
    },
    MuiInputBase: {
      styleOverrides: {
        root: { fontSize: '0.875rem' },
        // Small inputs are 34px high, matching the buttons next to them.
        sizeSmall: { '& .MuiInputBase-input': { paddingTop: 6.5, paddingBottom: 6.5 } },
      },
    },
    MuiChip: {
      defaultProps: { size: 'small' },
      styleOverrides: { root: { borderRadius: 6, fontWeight: 500 }, sizeSmall: { height: 22 } },
    },
    MuiTable: { defaultProps: { size: 'small' } },
    MuiTableCell: {
      styleOverrides: {
        root: { borderColor: border, fontSize: '0.8125rem' },
        head: { color: muted, fontWeight: 500, whiteSpace: 'nowrap' },
        sizeSmall: { paddingTop: 8, paddingBottom: 8 },
      },
    },
    MuiTableRow: {
      styleOverrides: { root: { '&.MuiTableRow-hover:hover': { backgroundColor: '#f7f6f4' } } },
    },
    MuiListItemButton: {
      styleOverrides: {
        root: {
          borderRadius: 6,
          '&.Mui-selected': { backgroundColor: alpha(vermilion, 0.08), color: ink },
          '&.Mui-selected:hover': { backgroundColor: alpha(vermilion, 0.12) },
        },
      },
    },
    MuiTooltip: {
      defaultProps: { disableInteractive: true },
      styleOverrides: { tooltip: { backgroundColor: ink, fontSize: '0.75rem', fontWeight: 500 } },
    },
    MuiLinearProgress: {
      styleOverrides: { root: { height: 4, borderRadius: 2, backgroundColor: '#f1efec' } },
    },
  },
})
