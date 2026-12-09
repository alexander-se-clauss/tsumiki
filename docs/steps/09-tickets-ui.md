# Step 09 – Tickets UI

## Goal

Everything around a single ticket: flat ticket table with filters, creation, the detail page with Markdown description and comments.

## Read

`docs/product.md` (Concepts, Workflow, Screens), `docs/spec/api.md` (Tickets, Comments), `docs/conventions.md` (Frontend).

## Tasks

1. **Shared components** in `components/`:
   - `StatusChip` (one colour per status, readable label such as "In progress"), `PriorityIcon` (with tooltip), `TypeIcon` (epic, task, bug), `UserAvatar`/`UserLabel` (agents get a small robot icon), `UserSelect` (project members, with "Unassigned"), `TicketKey` (link to `/t/:ticketKey`).
   - `MarkdownView` (`react-markdown` + `remark-gfm`, styled to match MUI typography, links open in a new tab, no raw HTML).
   - `MarkdownEditor` (`@mdxeditor/editor`): toolbar with headings, bold/italic, bullet/numbered/check lists, code and code blocks, links, tables, undo/redo. Value in and out is a Markdown string. Compact variant for comments.
2. **Tickets tab** `/p/:key/tickets`: table (key, type, title, status, priority, assignee, epic, updated) with server-side paging, sortable by order/updated/priority, filter bar (type, status multi-select, assignee incl. "Me" and "Unassigned", epic, text search with debounce). Filter state lives in a Redux slice or in the URL query (prefer URL). Row click opens the ticket.
3. **Create ticket** dialog (button available on all project tabs): type, title, description (Markdown editor), priority, assignee, epic (only epics of the project). Created ticket opens afterwards or shows a snackbar with a link.
4. **Ticket detail** `/t/:ticketKey`: two-column layout.
   - Main: title (click to edit), description (view mode with "Edit" → editor with Save/Cancel), comments below.
   - Sidebar: status select, priority select, assignee select, epic select, sprint select (planned and active sprints and "Backlog"), reporter, created/updated. Each change saves immediately with the current `version`; on **409** show a clear message ("This ticket was changed by someone else") with a "Reload" action instead of overwriting.
   - Comments: chronological list, `SYSTEM` comments rendered compactly and muted, `USER` comments with author, time, edit/delete for own comments, Markdown add-comment box.
   - Delete ticket (confirm dialog) returns to the ticket list.
   - Epic detail additionally lists its tickets with progress.
5. Polling: ticket detail and comments refresh every 15 seconds while visible, but never overwrite text the user is currently editing.

## Tests

- Table filters and paging query params (MSW).
- Create ticket flow.
- Detail: edit description, change status (sends version), 409 shows the conflict message, add/edit/delete comment.
- Markdown round trip of a representative sample (headings, lists, checklist, code, table) through editor and view.

## Acceptance criteria

- A human can create, find, edit and comment tickets entirely in the UI, including Markdown formatting.
- Changes made by an agent via API/MCP appear within the polling interval.

## Out of scope

Board, backlog planning, sprint creation, epics tab, drag and drop.
