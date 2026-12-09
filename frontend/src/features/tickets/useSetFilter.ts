import { useSearchParams } from 'react-router'

/** Sets a filter in the URL query (empty values remove it) and resets the page. */
export function useSetFilter() {
  const [params, setParams] = useSearchParams()
  return (name: string, values: string[]) => {
    const next = new URLSearchParams(params)
    next.delete(name)
    next.delete('page')
    values.filter(Boolean).forEach((v) => next.append(name, v))
    setParams(next)
  }
}
