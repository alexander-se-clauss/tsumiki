import { baseApi as api } from './baseApi'
const injectedRtkApi = api.injectEndpoints({
  endpoints: (build) => ({
    login: build.mutation<LoginApiResponse, LoginApiArg>({
      query: (queryArg) => ({
        url: `/api/auth/login`,
        method: 'POST',
        body: queryArg.loginRequest,
      }),
    }),
    logout: build.mutation<LogoutApiResponse, LogoutApiArg>({
      query: () => ({ url: `/api/auth/logout`, method: 'POST' }),
    }),
    me: build.query<MeApiResponse, MeApiArg>({
      query: () => ({ url: `/api/auth/me` }),
    }),
    changePassword: build.mutation<ChangePasswordApiResponse, ChangePasswordApiArg>({
      query: (queryArg) => ({
        url: `/api/auth/password`,
        method: 'POST',
        body: queryArg.changePasswordRequest,
      }),
    }),
    deleteComment: build.mutation<DeleteCommentApiResponse, DeleteCommentApiArg>({
      query: (queryArg) => ({ url: `/api/comments/${queryArg.id}`, method: 'DELETE' }),
    }),
    updateComment: build.mutation<UpdateCommentApiResponse, UpdateCommentApiArg>({
      query: (queryArg) => ({
        url: `/api/comments/${queryArg.id}`,
        method: 'PATCH',
        body: queryArg.commentCommand,
      }),
    }),
    listProjects: build.query<ListProjectsApiResponse, ListProjectsApiArg>({
      query: () => ({ url: `/api/projects` }),
    }),
    createProject: build.mutation<CreateProjectApiResponse, CreateProjectApiArg>({
      query: (queryArg) => ({
        url: `/api/projects`,
        method: 'POST',
        body: queryArg.createProjectCommand,
      }),
    }),
    deleteProject: build.mutation<DeleteProjectApiResponse, DeleteProjectApiArg>({
      query: (queryArg) => ({ url: `/api/projects/${queryArg.key}`, method: 'DELETE' }),
    }),
    getProject: build.query<GetProjectApiResponse, GetProjectApiArg>({
      query: (queryArg) => ({ url: `/api/projects/${queryArg.key}` }),
    }),
    updateProject: build.mutation<UpdateProjectApiResponse, UpdateProjectApiArg>({
      query: (queryArg) => ({
        url: `/api/projects/${queryArg.key}`,
        method: 'PATCH',
        body: queryArg.updateProjectCommand,
      }),
    }),
    listActivity: build.query<ListActivityApiResponse, ListActivityApiArg>({
      query: (queryArg) => ({
        url: `/api/projects/${queryArg.key}/activity`,
        params: {
          page: queryArg.page,
          size: queryArg.size,
        },
      }),
    }),
    listEpics: build.query<ListEpicsApiResponse, ListEpicsApiArg>({
      query: (queryArg) => ({ url: `/api/projects/${queryArg.key}/epics` }),
    }),
    listRepositories: build.query<ListRepositoriesApiResponse, ListRepositoriesApiArg>({
      query: (queryArg) => ({ url: `/api/projects/${queryArg.key}/github/repositories` }),
    }),
    connectRepository: build.mutation<ConnectRepositoryApiResponse, ConnectRepositoryApiArg>({
      query: (queryArg) => ({
        url: `/api/projects/${queryArg.key}/github/repositories`,
        method: 'POST',
        body: queryArg.connectRepositoryCommand,
      }),
    }),
    testRepository: build.mutation<TestRepositoryApiResponse, TestRepositoryApiArg>({
      query: (queryArg) => ({
        url: `/api/projects/${queryArg.key}/github/repositories/test`,
        method: 'POST',
        body: queryArg.connectRepositoryCommand,
      }),
    }),
    disconnectRepository: build.mutation<
      DisconnectRepositoryApiResponse,
      DisconnectRepositoryApiArg
    >({
      query: (queryArg) => ({
        url: `/api/projects/${queryArg.key}/github/repositories/${queryArg.id}`,
        method: 'DELETE',
      }),
    }),
    syncRepository: build.mutation<SyncRepositoryApiResponse, SyncRepositoryApiArg>({
      query: (queryArg) => ({
        url: `/api/projects/${queryArg.key}/github/repositories/${queryArg.id}/sync`,
        method: 'POST',
      }),
    }),
    replaceRepositoryToken: build.mutation<
      ReplaceRepositoryTokenApiResponse,
      ReplaceRepositoryTokenApiArg
    >({
      query: (queryArg) => ({
        url: `/api/projects/${queryArg.key}/github/repositories/${queryArg.id}/token`,
        method: 'PUT',
        body: queryArg.replaceTokenCommand,
      }),
    }),
    listMembers: build.query<ListMembersApiResponse, ListMembersApiArg>({
      query: (queryArg) => ({ url: `/api/projects/${queryArg.key}/members` }),
    }),
    removeMember: build.mutation<RemoveMemberApiResponse, RemoveMemberApiArg>({
      query: (queryArg) => ({
        url: `/api/projects/${queryArg.key}/members/${queryArg.userId}`,
        method: 'DELETE',
      }),
    }),
    addMember: build.mutation<AddMemberApiResponse, AddMemberApiArg>({
      query: (queryArg) => ({
        url: `/api/projects/${queryArg.key}/members/${queryArg.userId}`,
        method: 'PUT',
      }),
    }),
    listSprints: build.query<ListSprintsApiResponse, ListSprintsApiArg>({
      query: (queryArg) => ({
        url: `/api/projects/${queryArg.key}/sprints`,
        params: {
          state: queryArg.state,
        },
      }),
    }),
    createSprint: build.mutation<CreateSprintApiResponse, CreateSprintApiArg>({
      query: (queryArg) => ({
        url: `/api/projects/${queryArg.key}/sprints`,
        method: 'POST',
        body: queryArg.createSprintCommand,
      }),
    }),
    listTickets: build.query<ListTicketsApiResponse, ListTicketsApiArg>({
      query: (queryArg) => ({
        url: `/api/projects/${queryArg.key}/tickets`,
        params: {
          type: queryArg['type'],
          status: queryArg.status,
          assignee: queryArg.assignee,
          epic: queryArg.epic,
          sprint: queryArg.sprint,
          q: queryArg.q,
          sort: queryArg.sort,
          page: queryArg.page,
          size: queryArg.size,
        },
      }),
    }),
    createTicket: build.mutation<CreateTicketApiResponse, CreateTicketApiArg>({
      query: (queryArg) => ({
        url: `/api/projects/${queryArg.key}/tickets`,
        method: 'POST',
        body: queryArg.createTicketCommand,
      }),
    }),
    deleteSprint: build.mutation<DeleteSprintApiResponse, DeleteSprintApiArg>({
      query: (queryArg) => ({ url: `/api/sprints/${queryArg.id}`, method: 'DELETE' }),
    }),
    updateSprint: build.mutation<UpdateSprintApiResponse, UpdateSprintApiArg>({
      query: (queryArg) => ({
        url: `/api/sprints/${queryArg.id}`,
        method: 'PATCH',
        body: queryArg.updateSprintCommand,
      }),
    }),
    completeSprint: build.mutation<CompleteSprintApiResponse, CompleteSprintApiArg>({
      query: (queryArg) => ({
        url: `/api/sprints/${queryArg.id}/complete`,
        method: 'POST',
        body: queryArg.completeSprintCommand,
      }),
    }),
    startSprint: build.mutation<StartSprintApiResponse, StartSprintApiArg>({
      query: (queryArg) => ({ url: `/api/sprints/${queryArg.id}/start`, method: 'POST' }),
    }),
    nextTicket: build.query<NextTicketApiResponse, NextTicketApiArg>({
      query: (queryArg) => ({
        url: `/api/tickets/next`,
        params: {
          project: queryArg.project,
          status: queryArg.status,
        },
      }),
    }),
    deleteTicket: build.mutation<DeleteTicketApiResponse, DeleteTicketApiArg>({
      query: (queryArg) => ({ url: `/api/tickets/${queryArg.ticketKey}`, method: 'DELETE' }),
    }),
    getTicket: build.query<GetTicketApiResponse, GetTicketApiArg>({
      query: (queryArg) => ({ url: `/api/tickets/${queryArg.ticketKey}` }),
    }),
    updateTicket: build.mutation<UpdateTicketApiResponse, UpdateTicketApiArg>({
      query: (queryArg) => ({
        url: `/api/tickets/${queryArg.ticketKey}`,
        method: 'PATCH',
        body: queryArg.updateTicketCommand,
      }),
    }),
    listComments: build.query<ListCommentsApiResponse, ListCommentsApiArg>({
      query: (queryArg) => ({ url: `/api/tickets/${queryArg.ticketKey}/comments` }),
    }),
    addComment: build.mutation<AddCommentApiResponse, AddCommentApiArg>({
      query: (queryArg) => ({
        url: `/api/tickets/${queryArg.ticketKey}/comments`,
        method: 'POST',
        body: queryArg.commentCommand,
      }),
    }),
    moveTicket: build.mutation<MoveTicketApiResponse, MoveTicketApiArg>({
      query: (queryArg) => ({
        url: `/api/tickets/${queryArg.ticketKey}/move`,
        method: 'POST',
        body: queryArg.moveTicketCommand,
      }),
    }),
    revokeToken: build.mutation<RevokeTokenApiResponse, RevokeTokenApiArg>({
      query: (queryArg) => ({ url: `/api/tokens/${queryArg.id}`, method: 'DELETE' }),
    }),
    listUsers: build.query<ListUsersApiResponse, ListUsersApiArg>({
      query: (queryArg) => ({
        url: `/api/users`,
        params: {
          includeInactive: queryArg.includeInactive,
        },
      }),
    }),
    createUser: build.mutation<CreateUserApiResponse, CreateUserApiArg>({
      query: (queryArg) => ({
        url: `/api/users`,
        method: 'POST',
        body: queryArg.createUserCommand,
      }),
    }),
    updateUser: build.mutation<UpdateUserApiResponse, UpdateUserApiArg>({
      query: (queryArg) => ({
        url: `/api/users/${queryArg.id}`,
        method: 'PATCH',
        body: queryArg.updateUserCommand,
      }),
    }),
    listTokens: build.query<ListTokensApiResponse, ListTokensApiArg>({
      query: (queryArg) => ({ url: `/api/users/${queryArg.id}/tokens` }),
    }),
    createToken: build.mutation<CreateTokenApiResponse, CreateTokenApiArg>({
      query: (queryArg) => ({
        url: `/api/users/${queryArg.id}/tokens`,
        method: 'POST',
        body: queryArg.createTokenRequest,
      }),
    }),
  }),
  overrideExisting: false,
})
export { injectedRtkApi as generatedApi }
export type LoginApiResponse = /** status 200 OK */ UserView
export type LoginApiArg = {
  loginRequest: LoginRequest
}
export type LogoutApiResponse = unknown
export type LogoutApiArg = void
export type MeApiResponse = /** status 200 OK */ UserView
export type MeApiArg = void
export type ChangePasswordApiResponse = unknown
export type ChangePasswordApiArg = {
  changePasswordRequest: ChangePasswordRequest
}
export type DeleteCommentApiResponse = unknown
export type DeleteCommentApiArg = {
  id: number
}
export type UpdateCommentApiResponse = /** status 200 OK */ CommentView
export type UpdateCommentApiArg = {
  id: number
  commentCommand: CommentCommand
}
export type ListProjectsApiResponse = /** status 200 OK */ ProjectView[]
export type ListProjectsApiArg = void
export type CreateProjectApiResponse = /** status 201 Created */ ProjectView
export type CreateProjectApiArg = {
  createProjectCommand: CreateProjectCommand
}
export type DeleteProjectApiResponse = unknown
export type DeleteProjectApiArg = {
  key: string
}
export type GetProjectApiResponse = /** status 200 OK */ ProjectView
export type GetProjectApiArg = {
  key: string
}
export type UpdateProjectApiResponse = /** status 200 OK */ ProjectView
export type UpdateProjectApiArg = {
  key: string
  updateProjectCommand: UpdateProjectCommand
}
export type ListActivityApiResponse = /** status 200 OK */ PageViewActivityItem
export type ListActivityApiArg = {
  key: string
  page?: number
  size?: number
}
export type ListEpicsApiResponse = /** status 200 OK */ TicketDetail[]
export type ListEpicsApiArg = {
  key: string
}
export type ListRepositoriesApiResponse = /** status 200 OK */ RepositoriesView
export type ListRepositoriesApiArg = {
  key: string
}
export type ConnectRepositoryApiResponse =
  /** status 200 Reconnected */ ConnectionView | /** status 201 Created */ ConnectionView
export type ConnectRepositoryApiArg = {
  key: string
  connectRepositoryCommand: ConnectRepositoryCommand
}
export type TestRepositoryApiResponse = /** status 200 OK */ TestedRepositoryView
export type TestRepositoryApiArg = {
  key: string
  connectRepositoryCommand: ConnectRepositoryCommand
}
export type DisconnectRepositoryApiResponse = unknown
export type DisconnectRepositoryApiArg = {
  key: string
  id: number
}
export type SyncRepositoryApiResponse = unknown
export type SyncRepositoryApiArg = {
  key: string
  id: number
}
export type ReplaceRepositoryTokenApiResponse = /** status 200 OK */ ConnectionView
export type ReplaceRepositoryTokenApiArg = {
  key: string
  id: number
  replaceTokenCommand: ReplaceTokenCommand
}
export type ListMembersApiResponse = /** status 200 OK */ UserView[]
export type ListMembersApiArg = {
  key: string
}
export type RemoveMemberApiResponse = unknown
export type RemoveMemberApiArg = {
  key: string
  userId: number
}
export type AddMemberApiResponse = unknown
export type AddMemberApiArg = {
  key: string
  userId: number
}
export type ListSprintsApiResponse = /** status 200 OK */ SprintView[]
export type ListSprintsApiArg = {
  key: string
  state?: 'PLANNED' | 'ACTIVE' | 'CLOSED'
}
export type CreateSprintApiResponse = /** status 201 Created */ SprintView
export type CreateSprintApiArg = {
  key: string
  createSprintCommand: CreateSprintCommand
}
export type ListTicketsApiResponse = /** status 200 OK */ PageViewTicketSummary
export type ListTicketsApiArg = {
  key: string
  type?: 'EPIC' | 'TASK' | 'BUG'
  status?: ('BACKLOG' | 'DRAFT' | 'ANALYSIS' | 'IN_PROGRESS' | 'REVIEW' | 'DONE')[]
  assignee?: string
  epic?: string
  sprint?: string
  q?: string
  sort?: string
  page?: number
  size?: number
}
export type CreateTicketApiResponse = /** status 201 Created */ TicketDetail
export type CreateTicketApiArg = {
  key: string
  createTicketCommand: CreateTicketCommand
}
export type DeleteSprintApiResponse = unknown
export type DeleteSprintApiArg = {
  id: number
}
export type UpdateSprintApiResponse = /** status 200 OK */ SprintView
export type UpdateSprintApiArg = {
  id: number
  updateSprintCommand: UpdateSprintCommand
}
export type CompleteSprintApiResponse = /** status 200 OK */ SprintView
export type CompleteSprintApiArg = {
  id: number
  completeSprintCommand: CompleteSprintCommand
}
export type StartSprintApiResponse = /** status 200 OK */ SprintView
export type StartSprintApiArg = {
  id: number
}
export type NextTicketApiResponse = /** status 200 The next ticket */ TicketDetail
export type NextTicketApiArg = {
  project?: string
  status?: ('BACKLOG' | 'DRAFT' | 'ANALYSIS' | 'IN_PROGRESS' | 'REVIEW' | 'DONE')[]
}
export type DeleteTicketApiResponse = unknown
export type DeleteTicketApiArg = {
  ticketKey: string
}
export type GetTicketApiResponse = /** status 200 OK */ TicketDetail
export type GetTicketApiArg = {
  ticketKey: string
}
export type UpdateTicketApiResponse = /** status 200 OK */ TicketDetail
export type UpdateTicketApiArg = {
  ticketKey: string
  updateTicketCommand: UpdateTicketCommand
}
export type ListCommentsApiResponse = /** status 200 OK */ CommentView[]
export type ListCommentsApiArg = {
  ticketKey: string
}
export type AddCommentApiResponse = /** status 201 Created */ CommentView
export type AddCommentApiArg = {
  ticketKey: string
  commentCommand: CommentCommand
}
export type MoveTicketApiResponse = /** status 200 OK */ TicketDetail
export type MoveTicketApiArg = {
  ticketKey: string
  moveTicketCommand: MoveTicketCommand
}
export type RevokeTokenApiResponse = unknown
export type RevokeTokenApiArg = {
  id: number
}
export type ListUsersApiResponse = /** status 200 OK */ UserView[]
export type ListUsersApiArg = {
  includeInactive?: boolean
}
export type CreateUserApiResponse = /** status 201 Created */ UserView
export type CreateUserApiArg = {
  createUserCommand: CreateUserCommand
}
export type UpdateUserApiResponse = /** status 200 OK */ UserView
export type UpdateUserApiArg = {
  id: number
  updateUserCommand: UpdateUserCommand
}
export type ListTokensApiResponse = /** status 200 OK */ TokenView[]
export type ListTokensApiArg = {
  id: number
}
export type CreateTokenApiResponse = /** status 201 Created */ CreatedToken
export type CreateTokenApiArg = {
  id: number
  createTokenRequest: CreateTokenRequest
}
export type UserView = {
  active: boolean
  admin: boolean
  id: number
  login: string
  name: string
  type: 'HUMAN' | 'AGENT'
}
export type ProblemDetail = {
  detail?: string | null
  /** Validation errors: message by field */
  errors?: {
    [key: string]: string
  }
  instance?: string | null
  status?: number
  title?: string | null
  type?: string | null
}
export type LoginRequest = {
  login: string
  password: string
}
export type ChangePasswordRequest = {
  currentPassword: string
  newPassword: string
}
export type UserRef = {
  id: number
  login: string
  name: string
  type: 'HUMAN' | 'AGENT'
}
export type CommentView = {
  author: UserRef
  body: string
  createdAt: string
  id: number
  kind: 'USER' | 'SYSTEM'
  ticketKey: string
  updatedAt: string
}
export type CommentCommand = {
  body: string
}
export type ProjectView = {
  createdAt: string
  description: string
  key: string
  name: string
}
export type CreateProjectCommand = {
  description?: string
  key: string
  name: string
}
export type UpdateProjectCommand = {
  description?: string
  name?: string
}
export type TicketRef = {
  key: string
  title: string
  type: 'EPIC' | 'TASK' | 'BUG'
}
export type ActivityItem = {
  comment: CommentView
  ticket: TicketRef
}
export type PageViewActivityItem = {
  items: ActivityItem[]
  page: number
  size: number
  total: number
}
export type Progress = {
  done: number
  total: number
}
export type EpicRef = {
  key: string
  title: string
}
export type PullRequestState = 'OPEN' | 'MERGED' | 'CLOSED'
export type PullRequestView = {
  checks: 'NONE' | 'PENDING' | 'SUCCESS' | 'FAILURE'
  disconnected: boolean
  draft: boolean
  headRef: string
  number: number
  repository: string
  state: PullRequestState
  title: string
  updatedAt: string
  url: string
}
export type TicketDetail = {
  assignee: UserRef | null
  checklist: Progress | null
  commentCount: number
  createdAt: string
  description: string
  epic: EpicRef | null
  key: string
  priority: 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT'
  progress: Progress | null
  pullRequestState: PullRequestState | null
  pullRequests: PullRequestView[]
  reporter: UserRef
  sortOrder: number
  sprintId: number | null
  status: 'BACKLOG' | 'DRAFT' | 'ANALYSIS' | 'IN_PROGRESS' | 'REVIEW' | 'DONE'
  title: string
  type: 'EPIC' | 'TASK' | 'BUG'
  updatedAt: string
  version: number
}
export type ConnectionView = {
  errorCode:
    | ('CREDENTIALS' | 'ACCESS' | 'RATE_LIMIT' | 'NETWORK' | 'UPSTREAM' | 'KEY' | 'IDENTITY' | null)
    | ('CREDENTIALS' | 'ACCESS' | 'RATE_LIMIT' | 'NETWORK' | 'UPSTREAM' | 'KEY' | 'IDENTITY' | null)
  id: number
  lastSuccessAt: string | null
  nextAttemptAt: string | null
  repository: string
  state: 'DISCONNECTED' | 'IMPORTING' | 'CONNECTED' | 'SYNCING' | 'ERROR'
}
export type RepositoriesView = {
  configured: boolean
  repositories: ConnectionView[]
}
export type ConnectRepositoryCommand = {
  repository: string
  token: string
}
export type TestedRepositoryView = {
  repository: string
}
export type ReplaceTokenCommand = {
  token: string
}
export type SprintView = {
  endDate: string | null
  goal: string
  id: number
  name: string
  startDate: string | null
  state: 'PLANNED' | 'ACTIVE' | 'CLOSED'
}
export type CreateSprintCommand = {
  endDate?: string
  goal?: string
  name: string
  startDate?: string
}
export type TicketSummary = {
  assignee: UserRef | null
  checklist: Progress | null
  epic: EpicRef | null
  key: string
  priority: 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT'
  pullRequestState: PullRequestState | null
  sortOrder: number
  sprintId: number | null
  status: 'BACKLOG' | 'DRAFT' | 'ANALYSIS' | 'IN_PROGRESS' | 'REVIEW' | 'DONE'
  title: string
  type: 'EPIC' | 'TASK' | 'BUG'
  updatedAt: string
  version: number
}
export type PageViewTicketSummary = {
  items: TicketSummary[]
  page: number
  size: number
  total: number
}
export type CreateTicketCommand = {
  assigneeId?: number
  description?: string
  epicKey?: string
  priority?: 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT'
  sprintId?: number
  status?: 'BACKLOG' | 'DRAFT' | 'ANALYSIS' | 'IN_PROGRESS' | 'REVIEW' | 'DONE'
  title: string
  type: 'EPIC' | 'TASK' | 'BUG'
}
export type UpdateSprintCommand = {
  endDate?: string | null
  goal?: string
  name?: string
  startDate?: string | null
}
export type CompleteSprintCommand = {
  moveOpenTo: string
}
export type UpdateTicketCommand = {
  assigneeId?: number | null
  description?: string
  epicKey?: string | null
  priority?: 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT'
  sprintId?: number | null
  status?: 'BACKLOG' | 'DRAFT' | 'ANALYSIS' | 'IN_PROGRESS' | 'REVIEW' | 'DONE'
  title?: string
  version?: number
}
export type MoveTicketCommand = {
  afterKey?: string
  sprintId: number | null
  status?: 'BACKLOG' | 'DRAFT' | 'ANALYSIS' | 'IN_PROGRESS' | 'REVIEW' | 'DONE'
}
export type CreateUserCommand = {
  admin?: boolean
  login: string
  name: string
  password?: string
  type: 'HUMAN' | 'AGENT'
}
export type UpdateUserCommand = {
  active?: boolean
  admin?: boolean
  name?: string
  password?: string
}
export type TokenView = {
  createdAt: string
  id: number
  lastUsedAt: string | null
  name: string
  prefix: string
  revoked: boolean
}
export type CreatedToken = {
  token: string
  view: TokenView
}
export type CreateTokenRequest = {
  name: string
}
export const {
  useLoginMutation,
  useLogoutMutation,
  useMeQuery,
  useChangePasswordMutation,
  useDeleteCommentMutation,
  useUpdateCommentMutation,
  useListProjectsQuery,
  useCreateProjectMutation,
  useDeleteProjectMutation,
  useGetProjectQuery,
  useUpdateProjectMutation,
  useListActivityQuery,
  useListEpicsQuery,
  useListRepositoriesQuery,
  useConnectRepositoryMutation,
  useTestRepositoryMutation,
  useDisconnectRepositoryMutation,
  useSyncRepositoryMutation,
  useReplaceRepositoryTokenMutation,
  useListMembersQuery,
  useRemoveMemberMutation,
  useAddMemberMutation,
  useListSprintsQuery,
  useCreateSprintMutation,
  useListTicketsQuery,
  useCreateTicketMutation,
  useDeleteSprintMutation,
  useUpdateSprintMutation,
  useCompleteSprintMutation,
  useStartSprintMutation,
  useNextTicketQuery,
  useDeleteTicketMutation,
  useGetTicketQuery,
  useUpdateTicketMutation,
  useListCommentsQuery,
  useAddCommentMutation,
  useMoveTicketMutation,
  useRevokeTokenMutation,
  useListUsersQuery,
  useCreateUserMutation,
  useUpdateUserMutation,
  useListTokensQuery,
  useCreateTokenMutation,
} = injectedRtkApi
