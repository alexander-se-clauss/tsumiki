import { useEffect, useEffectEvent } from 'react'

/** Calls `handler` when `key` is pressed without modifiers, unless the user is typing in a field
 * or a dialog, menu or select list is open. */
export function useShortcut(key: string, handler: () => void) {
  const onKeyDown = useEffectEvent((event: KeyboardEvent) => {
    if (
      event.key !== key ||
      event.ctrlKey ||
      event.metaKey ||
      event.altKey ||
      isEditable(event.target) ||
      document.querySelector('[role="dialog"], [role="menu"], [role="listbox"]')
    ) {
      return
    }
    event.preventDefault()
    handler()
  })
  useEffect(() => {
    document.addEventListener('keydown', onKeyDown)
    return () => document.removeEventListener('keydown', onKeyDown)
  }, [])
}

function isEditable(target: EventTarget | null) {
  return (
    target instanceof HTMLElement &&
    (target.isContentEditable || ['INPUT', 'TEXTAREA', 'SELECT'].includes(target.tagName))
  )
}
