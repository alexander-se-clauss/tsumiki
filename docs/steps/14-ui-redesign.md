# Step 14 – UI redesign

## Goal

Make the UI calm, minimal and recognisable: no repeated information, space used where the work is, and a board that fits the window. Design only; no new features.

## Read

`docs/product.md` (Screens), `docs/conventions.md` (Frontend), steps 08 to 12.

## Design

- **Character**: ink on a near-white ground, warm greys, hairline borders and one vermilion accent (`#e0452b`, shu-iro). The accent marks only the primary action, the current page and the active sprint. The logo is three stacked blocks ("tsumiki"). System font stack, one type scale in `app/theme.ts` (20 / 15 / 14 / 13 / 12 px).
- **Layout**: a left sidebar holds the logo, the project switcher (project name and key), "Create ticket", the project pages (Board, Backlog, Epics, Tickets, Settings), Admin and the user menu. Below 1400 px window width it shrinks to an icon rail. The project name appears only in the switcher; pages no longer repeat it.
- **Page toolbar**: every page has one `PageHeader`: title and short meta on the left, actions on the right, filters below it. Filters are compact inline selects ("Assignee: Any").
- **Board**: full width and window height; only the lanes scroll. The header is one line: sprint name, dates, days left, done count and the goal. Cards show type, key, priority, assignee, a three-line title and the epic.
- **Backlog**: each sprint header is one line (name, Active marker, dates, ticket count, goal, actions).
- **Ticket**: no breadcrumb (the sidebar shows the project); the fields are a quiet panel whose outlines appear on hover; system comments show readable values ("Backlog → In progress").
- Status colours live in one map (`STATUS_COLORS` in `components/ticketMeta.ts`).

## Tests

- Existing tests stay green; assertions that relied on the project-name heading or the tabs use the sidebar instead.
- Board: the header shows the done count of the sprint.

## Acceptance criteria

- The project name is shown once per page.
- At 1280×800 and 1440×900 the board page does not scroll; the lanes do, and they span the full width.
- Sprint name, dates and goal share one line on the board and in the backlog.
- Lint, typecheck, unit tests and the e2e smoke test are green.

## Out of scope

Dark mode, a mobile layout, new fields or features.
