import type { FetchBaseQueryError } from '@reduxjs/toolkit/query'
import type { SerializedError } from '@reduxjs/toolkit'
import { generatedApi, type ProblemDetail } from './generated'

// Cache tags for the generated endpoints (enhanceEndpoints changes the api in place).
// Features import hooks and types from this file only.
generatedApi.enhanceEndpoints({
  endpoints: {
    me: { providesTags: ['Me'] },
    listUsers: { providesTags: ['User'] },
    createUser: { invalidatesTags: ['User'] },
    updateUser: { invalidatesTags: ['User', 'Member', 'Me'] },
    listTokens: { providesTags: ['User'] },
    createToken: { invalidatesTags: ['User'] },
    revokeToken: { invalidatesTags: ['User'] },
    listProjects: { providesTags: ['Project'] },
    getProject: { providesTags: ['Project'] },
    createProject: { invalidatesTags: ['Project'] },
    updateProject: { invalidatesTags: ['Project'] },
    deleteProject: { invalidatesTags: ['Project'] },
    listMembers: { providesTags: ['Member'] },
    addMember: { invalidatesTags: ['Member'] },
    removeMember: { invalidatesTags: ['Member'] },
    // Connecting and replacing a token go through sendSecret; the screen refetches the list.
    listRepositories: { providesTags: ['Repository'] },
    disconnectRepository: { invalidatesTags: ['Repository'] },
    syncRepository: { invalidatesTags: ['Repository'] },
    listTickets: { providesTags: ['Ticket'] },
    listEpics: { providesTags: ['Ticket'] },
    getTicket: { providesTags: ['Ticket'] },
    nextTicket: { providesTags: ['Ticket'] },
    // Ticket changes append system comments.
    createTicket: { invalidatesTags: ['Ticket'] },
    updateTicket: { invalidatesTags: ['Ticket', 'Comment'] },
    moveTicket: { invalidatesTags: ['Ticket', 'Comment'] },
    deleteTicket: { invalidatesTags: ['Ticket'] },
    // Activity items are comments with the title of their ticket.
    listActivity: { providesTags: ['Comment', 'Ticket'] },
    // Comments change the comment count of a ticket.
    listComments: { providesTags: ['Comment'] },
    addComment: { invalidatesTags: ['Comment', 'Ticket'] },
    updateComment: { invalidatesTags: ['Comment'] },
    deleteComment: { invalidatesTags: ['Comment', 'Ticket'] },
    // Sprint lifecycle moves tickets between sprint and backlog.
    listSprints: { providesTags: ['Sprint'] },
    createSprint: { invalidatesTags: ['Sprint'] },
    updateSprint: { invalidatesTags: ['Sprint'] },
    startSprint: { invalidatesTags: ['Sprint'] },
    completeSprint: { invalidatesTags: ['Sprint', 'Ticket', 'Comment'] },
    deleteSprint: { invalidatesTags: ['Sprint', 'Ticket', 'Comment'] },
  },
})

export * from './generated'
export { sendSecret } from './baseApi'

// The code generator exports no lazy hooks; the search field fetches a result on Enter.
export const useLazyListTicketsQuery = generatedApi.endpoints.listTickets.useLazyQuery

/** The problem details of a failed request, if the server sent some. */
export function problemOf(error: RequestError | undefined): ProblemDetail | undefined {
  if (error && 'status' in error && typeof error.data === 'object' && error.data !== null) {
    return error.data as ProblemDetail
  }
  return undefined
}

type RequestError = FetchBaseQueryError | SerializedError

/** A title and an optional detail for a failed request, for display: the problem details if
 * the server sent some, otherwise a message for network loss or an unexpected response. */
export function describeError(error: RequestError): { title: string; detail?: string } {
  const problem = problemOf(error)
  if (problem) {
    return { title: problem.title ?? 'Something went wrong', detail: problem.detail ?? undefined }
  }
  if (!('status' in error)) {
    return { title: 'Something went wrong', detail: error.message }
  }
  if (error.status === 'FETCH_ERROR') {
    return { title: 'Server not reachable', detail: 'Check your connection and try again.' }
  }
  const status = 'originalStatus' in error ? error.originalStatus : error.status
  return {
    title: 'Something went wrong',
    detail: `Unexpected response from the server (${status}).`,
  }
}

/** Query options for lists: refresh every 15 s so agent changes show up, but only while the tab
 * is visible (needs `setupListeners`, see `createStore`). */
export const listPolling = { pollingInterval: 15_000, skipPollingIfUnfocused: true }
