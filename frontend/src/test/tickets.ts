import { http, HttpResponse } from 'msw/http'
import type { ProjectView, TicketDetail, UserRef } from '../api/api'
import { admin } from './server'

export const project: ProjectView = {
  key: 'APP',
  name: 'My App',
  description: '',
  createdAt: '2026-12-01T10:00:00Z',
}

export const agent: UserRef = { id: 2, login: 'claude-code', name: 'Claude Code', type: 'AGENT' }

export function ticket(overrides: Partial<TicketDetail> = {}): TicketDetail {
  return {
    key: 'APP-1',
    type: 'TASK',
    title: 'Fix login',
    description: 'Old text',
    status: 'BACKLOG',
    priority: 'MEDIUM',
    assignee: null,
    reporter: admin,
    epic: null,
    sprintId: null,
    progress: null,
    checklist: null,
    commentCount: 0,
    pullRequests: [],
    pullRequestState: null,
    sortOrder: 1000,
    version: 3,
    createdAt: '2026-12-08T10:00:00Z',
    updatedAt: '2026-12-08T10:00:00Z',
    ...overrides,
  }
}

/** The project-level lookups that ticket screens load (user, project, members, epics, sprints). */
export function projectHandlers() {
  return [
    http.get('/api/auth/me', () => HttpResponse.json(admin)),
    http.get('/api/projects', () => HttpResponse.json([project])),
    http.get('/api/projects/APP', () => HttpResponse.json(project)),
    http.get('/api/projects/APP/members', () =>
      HttpResponse.json([admin, { ...agent, admin: false, active: true }]),
    ),
    http.get('/api/projects/APP/epics', () => HttpResponse.json([])),
    http.get('/api/projects/APP/sprints', () => HttpResponse.json([])),
  ]
}
