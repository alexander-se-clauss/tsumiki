import { useEffect } from 'react'

/** Sets the browser tab title to "<title> · Tsumiki" while the calling page is shown. */
export function useDocumentTitle(title: string | undefined) {
  useEffect(() => {
    document.title = title ? `${title} · Tsumiki` : 'Tsumiki'
  }, [title])
}
