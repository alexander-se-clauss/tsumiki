import { Box, Link } from '@mui/material'
import Markdown, { type Components } from 'react-markdown'
import { Link as RouterLink } from 'react-router'
import remarkGfm from 'remark-gfm'
import { remarkTicketKeys } from './remarkTicketKeys'

// Raw HTML in the Markdown is not rendered (react-markdown's default without rehype-raw).
const components: Components = {
  a: ({ href, children }) =>
    href?.startsWith('/t/') ? (
      <Link component={RouterLink} to={href}>
        {children}
      </Link>
    ) : (
      <Link href={href} target="_blank" rel="noopener noreferrer">
        {children}
      </Link>
    ),
}

/** Renders Markdown (GFM: tables, checklists, strikethrough) in the theme's typography. */
export function MarkdownView({ markdown }: { markdown: string }) {
  return (
    <Box
      sx={(theme) => ({
        ...theme.typography.body1,
        wordBreak: 'break-word',
        '& > :first-child': { mt: 0 },
        '& > :last-child': { mb: 0 },
        '& h1': theme.typography.h2,
        '& h2': theme.typography.h3,
        '& h3, & h4, & h5, & h6': { ...theme.typography.subtitle1, fontWeight: 600 },
        '& h1, & h2, & h3, & h4, & h5, & h6': { mt: 2, mb: 1 },
        '& p, & ul, & ol, & pre, & table, & blockquote': { mt: 0, mb: 1.5 },
        '& ul, & ol': { pl: 3 },
        '& li.task-list-item': { listStyle: 'none', ml: -3 },
        '& code': {
          fontFamily: 'ui-monospace, SFMono-Regular, Menlo, monospace',
          fontSize: '0.8125rem',
          bgcolor: 'grey.100',
          borderRadius: 0.5,
          px: 0.5,
        },
        '& pre': { bgcolor: 'grey.100', borderRadius: 1, p: 1.5, overflowX: 'auto' },
        '& pre code': { p: 0, bgcolor: 'transparent' },
        '& blockquote': {
          borderLeft: 3,
          borderColor: 'divider',
          color: 'text.secondary',
          pl: 1.5,
          mx: 0,
        },
        '& table': { borderCollapse: 'collapse' },
        '& th, & td': { border: 1, borderColor: 'divider', px: 1, py: 0.5, textAlign: 'left' },
        '& th': { bgcolor: 'grey.50', fontWeight: 600 },
      })}
    >
      <Markdown remarkPlugins={[remarkGfm, remarkTicketKeys]} components={components}>
        {markdown}
      </Markdown>
    </Box>
  )
}
