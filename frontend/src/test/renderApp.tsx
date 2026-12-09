import { render } from '@testing-library/react'
import { createMemoryRouter } from 'react-router'
import { App } from '../app/App'
import { routes } from '../app/routes'
import { createStore } from '../app/store'

/** Renders the whole app with a fresh store at the given path. */
export function renderApp(path: string) {
  const router = createMemoryRouter(routes, { initialEntries: [path] })
  render(<App store={createStore()} router={router} />)
  return router
}
