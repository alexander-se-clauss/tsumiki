import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { MarkdownEditor } from './MarkdownEditor'
import { MarkdownView } from './MarkdownView'

const SAMPLE = `# Title

Some **bold** and *italic* text with \`code\`.

* one
* two

1. first
2. second

* [ ] open
* [x] done

\`\`\`ts
const x = 1
\`\`\`

| A | B |
| - | - |
| 1 | 2 |
`

describe('markdown', () => {
  it('round-trips a sample through editor and view', async () => {
    const onChange = vi.fn()
    const user = userEvent.setup()
    render(<MarkdownEditor value={SAMPLE} onChange={onChange} />)
    const [editable] = await screen.findAllByRole('textbox')
    await user.click(within(editable).getByText('Title'))
    await user.keyboard('!')
    await waitFor(() => expect(onChange).toHaveBeenCalled())
    const markdown = onChange.mock.lastCall?.[0] as string
    // Typing at the caret (start of the heading) is the only change; everything else survives.
    expect(markdown.trim()).toBe(SAMPLE.replace('# Title', '# !Title').trim())

    const view = render(<MarkdownView markdown={markdown} />).container
    expect(within(view).getByRole('heading', { level: 1, name: '!Title' })).toBeInTheDocument()
    expect(within(view).getByText('bold').tagName).toBe('STRONG')
    expect(within(view).getAllByRole('list')).toHaveLength(3)
    expect(
      within(view)
        .getAllByRole('checkbox')
        .map((c) => (c as HTMLInputElement).checked),
    ).toEqual([false, true])
    expect(within(view).getByText('const x = 1').closest('pre')).toBeInTheDocument()
    expect(within(view).getByRole('table')).toHaveTextContent('AB12')
  })
})
