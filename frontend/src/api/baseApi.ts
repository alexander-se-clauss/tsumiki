import {
  createApi,
  fetchBaseQuery,
  type BaseQueryFn,
  type FetchArgs,
  type FetchBaseQueryError,
} from '@reduxjs/toolkit/query/react'

const SAFE_METHODS = ['GET', 'HEAD', 'OPTIONS']

function csrfToken(): string | undefined {
  const cookie = document.cookie.split('; ').find((c) => c.startsWith('XSRF-TOKEN='))
  return cookie && decodeURIComponent(cookie.slice('XSRF-TOKEN='.length))
}

// The generated endpoints already carry the full path (/api/...) from the OpenAPI document.
// An absolute origin keeps fetch working in tests (Node rejects relative URLs).
const origin = window.location.origin

// Arrays become repeated parameters (`status=A&status=B`) as the API expects; the default would
// join them with commas.
function serializeParams(params: Record<string, unknown>): string {
  const search = new URLSearchParams()
  for (const [name, value] of Object.entries(params)) {
    for (const item of Array.isArray(value) ? value : [value]) {
      if (item !== undefined) {
        search.append(name, String(item))
      }
    }
  }
  return search.toString()
}

const rawBaseQuery = fetchBaseQuery({
  baseUrl: origin,
  credentials: 'include',
  paramsSerializer: serializeParams,
  prepareHeaders: async (headers, { arg }) => {
    const method = typeof arg === 'string' ? 'GET' : (arg.method ?? 'GET').toUpperCase()
    if (SAFE_METHODS.includes(method)) {
      return headers
    }
    // The server sets the token cookie on every API response, but a fresh login page (or one
    // right after logout, which removes the token) has not made a request yet: fetch it first.
    if (!csrfToken()) {
      await fetch(`${origin}/api/auth/me`, { credentials: 'include' })
    }
    const token = csrfToken()
    if (token) {
      headers.set('X-XSRF-TOKEN', token)
    }
    return headers
  },
})

// Endpoints that answer 401 as part of their normal flow (wrong password, not logged in).
const EXPECTED_401 = ['login', 'me']

/** On an unexpected 401 the session is gone: drop all cached data, `me` then refetches and the
 * protected routes redirect to the login page. */
const baseQuery: BaseQueryFn<string | FetchArgs, unknown, FetchBaseQueryError> = async (
  args,
  api,
  extraOptions,
) => {
  const result = await rawBaseQuery(args, api, extraOptions)
  if (result.error?.status === 401 && !EXPECTED_401.includes(api.endpoint)) {
    api.dispatch(baseApi.util.resetApiState())
  }
  return result
}

// Endpoints are generated from the OpenAPI document into generated.ts and tagged in api.ts.
export const baseApi = createApi({
  reducerPath: 'api',
  baseQuery,
  tagTypes: ['Me', 'User', 'Project', 'Member', 'Ticket', 'Comment', 'Sprint'],
  endpoints: () => ({}),
})
