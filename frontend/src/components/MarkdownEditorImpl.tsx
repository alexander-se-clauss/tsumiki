import {
  BlockTypeSelect,
  BoldItalicUnderlineToggles,
  CodeToggle,
  CreateLink,
  InsertCodeBlock,
  InsertTable,
  ListsToggle,
  MDXEditor,
  Separator,
  UndoRedo,
  codeBlockPlugin,
  codeMirrorPlugin,
  headingsPlugin,
  linkDialogPlugin,
  linkPlugin,
  listsPlugin,
  markdownShortcutPlugin,
  quotePlugin,
  tablePlugin,
  thematicBreakPlugin,
  toolbarPlugin,
} from '@mdxeditor/editor'
import '@mdxeditor/editor/style.css'
import { Box } from '@mui/material'

import type { MarkdownEditorProps } from './MarkdownEditor'

const CODE_LANGUAGES = {
  '': 'Plain text',
  bash: 'Bash',
  java: 'Java',
  js: 'JavaScript',
  json: 'JSON',
  sql: 'SQL',
  ts: 'TypeScript',
  tsx: 'TSX',
  yaml: 'YAML',
}

function plugins() {
  return [
    headingsPlugin({ allowedHeadingLevels: [1, 2, 3] }),
    listsPlugin(),
    quotePlugin(),
    thematicBreakPlugin(),
    linkPlugin(),
    linkDialogPlugin(),
    tablePlugin(),
    codeBlockPlugin({ defaultCodeBlockLanguage: '' }),
    codeMirrorPlugin({ codeBlockLanguages: CODE_LANGUAGES }),
    markdownShortcutPlugin(),
    toolbarPlugin({
      toolbarContents: () => (
        <>
          <UndoRedo />
          <Separator />
          <BlockTypeSelect />
          <BoldItalicUnderlineToggles options={['Bold', 'Italic']} />
          <CodeToggle />
          <Separator />
          <ListsToggle />
          <Separator />
          <CreateLink />
          <InsertTable />
          <InsertCodeBlock />
        </>
      ),
    }),
  ]
}

/** The editor itself, loaded lazily through `MarkdownEditor`. */
export default function MarkdownEditorImpl({
  value,
  onChange,
  compact = false,
  placeholder,
  autoFocus,
}: MarkdownEditorProps) {
  return (
    <Box
      sx={(theme) => ({
        border: 1,
        borderColor: 'divider',
        borderRadius: 1,
        bgcolor: 'background.paper',
        '&:focus-within': { borderColor: 'primary.main' },
        '& .mdxeditor': { fontFamily: theme.typography.fontFamily },
        '& .mdxeditor-toolbar': { borderRadius: 0, bgcolor: 'grey.50' },
        '& [contenteditable]': {
          ...theme.typography.body1,
          minHeight: compact ? 72 : 200,
          px: 1.5,
          py: 1,
        },
      })}
    >
      <MDXEditor
        markdown={value}
        onChange={(markdown, initialMarkdownNormalize) => {
          if (!initialMarkdownNormalize) {
            onChange(markdown)
          }
        }}
        plugins={plugins()}
        placeholder={placeholder}
        autoFocus={autoFocus}
      />
    </Box>
  )
}
