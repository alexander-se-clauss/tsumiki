# Step 10 – Backlog and sprints UI

## Goal

Plan work: a backlog view with sprint sections, drag and drop planning and the sprint lifecycle.

## Read

`docs/product.md` (Concepts, Screens), `docs/spec/api.md` (Tickets → move, Sprints).

## Tasks

1. **Backlog tab** `/p/:key/backlog`: vertical list of sections:
   - the **active sprint** (header with name, goal, dates, ticket count, "Complete sprint"),
   - **planned sprints** (header with "Start sprint", edit, delete),
   - the **backlog** (tickets without sprint) at the bottom.
   Closed sprints are not shown here (optional collapsed "Closed sprints" section with read-only lists is allowed, keep it minimal).
2. Rows: compact ticket rows (type icon, key, title, epic chip, priority, assignee, status chip). Epics are not shown as rows (they are managed in the Epics tab). Filter bar: text search, assignee, epic, "hide done" (default on).
3. **Drag and drop** with `@hello-pangea/dnd`: reorder within a section and move between sections. Each drop calls `POST /api/tickets/{key}/move` with `sprintId` of the target section and `afterKey` of the item above (or none for the top). Update the cache optimistically and roll back on error.
4. **Sprint dialogs**: create sprint (name with sensible default like "Sprint N", goal, dates), edit sprint, start (confirm; error if another sprint is active), complete (dialog explains how many tickets are not done and asks where they go: backlog or one of the planned sprints), delete planned sprint (confirm).
5. Inline "create ticket" at the bottom of a section (title only, creates a `TASK` in that sprint/backlog with a quick Enter).
6. Empty states for every section with a short hint.

## Tests

- Drag within a section and between sections sends the expected `move` payloads (simulate via the library's testing approach or extract the drop handler into a pure function and test that thoroughly).
- Sprint start/complete flows including the 409 case and the move-open-tickets choice.
- Optimistic update rollback on error.

## Acceptance criteria

- A human can create sprints, plan tickets into them by dragging, start a sprint and complete it with the unfinished tickets going to the backlog or the next sprint.

## Out of scope

The board view, bulk operations, sprint capacity or velocity.
