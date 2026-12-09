import { CssBaseline, ThemeProvider } from '@mui/material'
import { Provider } from 'react-redux'
import { RouterProvider, type createBrowserRouter } from 'react-router'
import type { AppStore } from './store'
import { theme } from './theme'

type Props = {
  store: AppStore
  router: ReturnType<typeof createBrowserRouter>
}

export function App({ store, router }: Props) {
  return (
    <Provider store={store}>
      <ThemeProvider theme={theme}>
        <CssBaseline />
        <RouterProvider router={router} />
      </ThemeProvider>
    </Provider>
  )
}
