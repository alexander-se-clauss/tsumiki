import { HttpResponse } from 'msw/http'
import { setupServer } from 'msw/node'
import type { UserView } from '../api/api'

/** Network mock for all tests; each test adds its handlers with `server.use`. */
export const server = setupServer()

export const admin: UserView = {
  id: 1,
  login: 'admin',
  name: 'Admin',
  type: 'HUMAN',
  admin: true,
  active: true,
}

export function problem(status: number, title: string) {
  return HttpResponse.json({ status, title }, { status })
}
