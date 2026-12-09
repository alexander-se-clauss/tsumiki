# Step 06 – Comments, epics and sprints API

## Goal

Complete the backend: comments, the epics listing and the full sprint lifecycle.

## Read

`docs/spec/api.md` (Comments, Sprints, Tickets → epics), `docs/product.md` (Concepts), `docs/spec/data-model.md`.

## Tasks

1. **`CommentService`** (public, package `ticket`): list (oldest first), add `USER` comment, edit own, delete own (admin may delete any `USER` comment). `SYSTEM` comments are read-only. Body must not be blank. Visibility via project membership of the ticket. Update `updated_at` on edit.
2. **Epics listing**: `GET /api/projects/{key}/epics` returns `TicketDetail`s of type `EPIC` with `progress`, without description, sorted by `sortOrder`. Implement with one aggregate query, not one query per epic.
3. **`SprintService`** (public, package `sprint`) with `SprintView` and commands:
   - create (`PLANNED`), update (not `CLOSED`), list with state filter and the specified ordering, delete (`PLANNED` only; tickets return to the backlog, appended to the end, with a system comment).
   - **start**: `PLANNED` → `ACTIVE`, `startDate` defaults to today (via `Clock`), 409 if another sprint is active.
   - **complete**: `ACTIVE` → `CLOSED`, `endDate` defaults to today. Tickets with status other than `DONE` move to `moveOpenTo` (`"BACKLOG"` or a `PLANNED` sprint of the same project, else 400/409) and receive system comments; `DONE` tickets stay.
   `ticket` already depends on `sprint`, so the sprint service must not call `TicketService`: it publishes synchronous events (for example sprint completing/deleting) that `TicketService` handles in the same transaction (see `docs/architecture.md`, as `MemberRemovingEvent` in step 5).
4. Controllers in `web`: `CommentController`, `SprintController`, epics endpoint in the project/ticket controller as appropriate.

## Tests

- Comments: add/list ordering, edit/delete own vs other (403), admin delete, system comments immutable, blank body 400, non-member 404.
- Epics: progress counts (including epics without tickets), no N+1 (assert query count or use a statistics check).
- Sprints: full lifecycle, only one active sprint (409), complete with `moveOpenTo` backlog and planned sprint, invalid target, delete rules, closed sprint cannot be edited or receive tickets.
- Dates default via fixed `Clock`.

## Acceptance criteria

- All endpoints of the Comments, Sprints and epics sections of `docs/spec/api.md` behave as specified.
- The whole REST API of `docs/spec/api.md` is implemented. `verify` green.

## Out of scope

MCP, UI.
