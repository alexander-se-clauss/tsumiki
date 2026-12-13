import type { Link, Parent, RootContent, Text } from 'mdast'

export function remarkTicketKeys() {
  return function visit(parent: Parent) {
    parent.children = parent.children.flatMap<RootContent>((node) => {
      if (node.type === 'text') return linkKeys(node)
      if ('children' in node && node.type !== 'link' && node.type !== 'linkReference') {
        visit(node)
      }
      return node
    })
  }
}

function linkKeys(text: Text): (Text | Link)[] {
  const parts: (Text | Link)[] = []
  let start = 0
  for (const match of text.value.matchAll(/\b[A-Z][A-Z0-9]{1,9}-\d+\b/g)) {
    if (match.index > start) {
      parts.push({ type: 'text', value: text.value.slice(start, match.index) })
    }
    const key = match[0]
    parts.push({ type: 'link', url: `/t/${key}`, children: [{ type: 'text', value: key }] })
    start = match.index + key.length
  }
  if (!start) return [text]
  if (start < text.value.length) parts.push({ type: 'text', value: text.value.slice(start) })
  return parts
}
