# Step 11 – Board

## Goal

The board of the active sprint with one lane per status and drag and drop between lanes.

## Read

`docs/product.md` (Workflow, Screens), `docs/spec/api.md` (Tickets → move, list filters).

## Tasks

1. **Board tab** `/p/:key/board` (default tab of a project): loads the tickets of the active sprint (`sprint=active`, one page of 200 like a backlog section, with a "Showing the first N of M tickets" note beyond that) and shows six lanes in workflow order: Backlog, Draft, Analysis, In progress, Review, Done. Each lane header shows the status name and ticket count. Lanes scroll vertically, the board fits a laptop width without horizontal scrolling where possible.
2. **Cards**: key, title (two lines max), type icon, priority icon, assignee avatar, epic chip. Click opens the ticket. Cards of agents' tickets look the same as others.
3. **Drag and drop**: moving a card to another lane (and position) calls `POST /api/tickets/{key}/move` with the active sprint id, the new `status` and `afterKey` of the card above. Optimistic update with rollback and an error snackbar.
4. **Filters** (simple, above the board): "Only my tickets", assignee select, epic select, text search. "Only my tickets" is a switch for the assignee filter `me`, so it and the assignee select always agree.
5. **No active sprint**: friendly empty state with a link to the Backlog tab ("Start a sprint"). With an active sprint, the header shows sprint name, goal, dates and a "Complete sprint" button that opens the same complete dialog as the Backlog tab, on the board.
6. Polling every 15 seconds; do not interrupt an ongoing drag.

## Tests

- Lane grouping and ordering by `sortOrder`.
- Drop handler produces the right `status`, `sprintId`, `afterKey` for: empty lane, top, middle, bottom, same lane reorder.
- Filters.
- No-active-sprint empty state.

## Acceptance criteria

- With an active sprint, tickets can be dragged across lanes; a status change made by an agent appears on the board within the polling interval.

## Out of scope

Swimlanes per assignee or epic, WIP limits, card colours beyond status/priority basics.
