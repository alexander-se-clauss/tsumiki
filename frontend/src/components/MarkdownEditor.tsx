import { Skeleton } from '@mui/material'
import { lazy, Suspense } from 'react'

export type MarkdownEditorProps = {
  value: string
  onChange: (markdown: string) => void
  /** Smaller editing area, for comments. */
  compact?: boolean
  placeholder?: string
  autoFocus?: boolean
}

// The editor (Lexical, CodeMirror) is most of the bundle; load it only when someone edits.
const MarkdownEditorImpl = lazy(() => import('./MarkdownEditorImpl'))

/**
 * WYSIWYG Markdown editor; value in and out is a Markdown string. The value is only read on
 * mount (the editor keeps its own state), so remount with a `key` to load a different text.
 */
export function MarkdownEditor(props: MarkdownEditorProps) {
  return (
    <Suspense
      fallback={
        <Skeleton
          variant="rounded"
          height={props.compact ? 112 : 240}
          aria-label="Loading editor"
        />
      }
    >
      <MarkdownEditorImpl {...props} />
    </Suspense>
  )
}
