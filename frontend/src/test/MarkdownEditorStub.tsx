import { useState } from 'react'
import type { MarkdownEditor } from '../components/MarkdownEditor'

/**
 * Plain textarea in place of the Markdown editor for feature tests: Lexical does not accept typing
 * into an empty paragraph under jsdom. The real editor is covered by `markdown.test.tsx`.
 * Use with `vi.mock('…/components/MarkdownEditor', () => import('…/test/MarkdownEditorStub'))`.
 */
export const MarkdownEditorStub: typeof MarkdownEditor = ({ value, onChange, placeholder }) => {
  // Like the real editor, the value is only read on mount.
  const [text, setText] = useState(value)
  return (
    <textarea
      aria-label={placeholder ?? 'Markdown editor'}
      value={text}
      onChange={(e) => {
        setText(e.target.value)
        onChange(e.target.value)
      }}
    />
  )
}

export { MarkdownEditorStub as MarkdownEditor }
