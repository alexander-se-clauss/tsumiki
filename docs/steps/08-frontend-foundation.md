# Step 08 – Frontend foundation

## Goal

The frontend shell: typed API layer with RTK Query, theme, layout, routing, login and the project list. After this step a human can log in, see and create projects.

## Read

`docs/architecture.md` (Frontend structure), `docs/conventions.md` (Frontend), `docs/spec/api.md` (Conventions, Auth, Projects).

## Tasks

1. **API layer** in `src/api/`:
   - One `baseApi` (`createApi` + `fetchBaseQuery`) with `credentials: 'include'`, base URL `/api`, the CSRF header (`X-XSRF-TOKEN` read from the `XSRF-TOKEN` cookie) on mutating requests, and tag types: `Me`, `User`, `Project`, `Member`, `Ticket`, `Comment`, `Sprint`.
   - A global 401 handler: clear the session state and redirect to `/login`.
   - Types and endpoints from the OpenAPI document (`@rtk-query/codegen-openapi` preferred, config checked in, `npm run api:generate` script that reads the committed `docs/spec/openapi.json`, so no running backend is needed). Fallback if codegen is a poor fit: `openapi-typescript` types plus hand-written endpoints. Keep the choice in one place and document it in `docs/architecture.md`.
   - Tag-based invalidation for all mutations that exist so far; lists use `pollingInterval: 15000` through a small shared hook that only polls while the tab is visible.
2. **Theme** (`app/theme.ts`): clean light MUI theme, neutral palette with one accent colour, system font stack, compact density suitable for a data-heavy desktop UI, consistent 8px spacing, subtle borders instead of heavy shadows.
3. **Layout**: top app bar (product name, project switcher, user menu with "Change password", "Admin" for admins, "Sign out"), content area with a max width and sensible padding, project area with tabs placeholder (Board, Backlog, Epics, Tickets, Settings — the tabs of later steps may be disabled or hidden until they exist).
4. **Routing** (React Router): `/login`, `/` (projects), `/p/:key/*` (project area), `/t/:ticketKey` (ticket detail), `/admin/users`. Protected routes redirect to `/login` when `GET /api/auth/me` returns 401; after login return to the original location.
5. **Auth feature**: login page (login, password, error message), logout, change-password dialog.
6. **Projects feature**: project list (key, name, description) with an empty state, "Create project" dialog (key validation as in the spec, server errors inline), navigation into a project.
7. Shared building blocks needed from now on, kept small: `ConfirmDialog`, `ErrorAlert` (renders problem details), `PageHeader`, loading skeleton helper.
8. Slices only for UI state; none needed yet beyond an optional `ui` slice.

## Tests

- Login flow (success, wrong password, redirect to original route) with MSW.
- Protected route redirects when unauthenticated.
- Create project dialog: validation and success.
- CSRF header is sent on mutations.

## Acceptance criteria

- Against a running backend: log in as the bootstrap admin, create a project, see it in the list, log out.
- `lint`, `typecheck`, `test` green; `verify` builds the jar with the UI.

## Out of scope

Tickets, boards, admin pages (only the menu entry may exist), dark mode.
