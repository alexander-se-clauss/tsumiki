import { render, screen } from '@testing-library/react'
import { createMemoryRouter } from 'react-router'
import { describe, expect, it } from 'vitest'
import { App } from './App'
import { routes } from './routes'
import { createStore } from './store'

describe('App', () => {
  it('renders the start page', () => {
    render(<App store={createStore()} router={createMemoryRouter(routes)} />)

    expect(screen.getByRole('heading', { name: 'Tsumiki' })).toBeInTheDocument()
  })
})
