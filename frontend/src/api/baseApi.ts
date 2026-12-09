import { createApi, fetchBaseQuery } from '@reduxjs/toolkit/query/react'

// Endpoints are injected per feature (step 8 onwards).
export const baseApi = createApi({
  reducerPath: 'api',
  baseQuery: fetchBaseQuery({ baseUrl: '/api', credentials: 'same-origin' }),
  endpoints: () => ({}),
})
