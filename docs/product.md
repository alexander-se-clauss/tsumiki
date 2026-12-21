# Product

## Purpose

A simple tool to manage the development of one or a few projects. It replaces the heavy parts of Jira with a small, fast, clean subset. It must be pleasant for people and trivial for AI agents to use.

## Users

| User type | How they use it |
|---|---|
| Human | Browser UI on laptop or PC (not mobile). Local account with login and password. |
| Agent | A user of type `AGENT` (for example "claude-code"). Uses the REST API or MCP with an API token. Can be assigned tickets, comment and change status exactly like a human. |

Humans and agents have the same capabilities inside a project. The only differences: agents cannot log in with a password, and only humans can be admins.

## Concepts

- **Project**: has a unique key (`APP`), a name, a description and members. Everything else lives inside a project.
- **Ticket**: the single central concept. Type `EPIC`, `TASK` or `BUG`. Identified by a key such as `APP-42` (project key + running number). Has title, Markdown description, status, priority, assignee, reporter, comments.
- **Epic**: a ticket of type `EPIC` that groups tasks and bugs. Has its own description, status and comments. Progress is derived (done tickets / all tickets). Epics are never put into a sprint.
- **Sprint**: a time box inside a project with name, goal and optional dates. States: `PLANNED` → `ACTIVE` → `CLOSED`. At most one active sprint per project.
- **Comment**: Markdown text on a ticket. There are user comments and system comments (automatic log lines like "Status: ANALYSIS → IN_PROGRESS").
- **Backlog**: all tickets of a project that are not in a sprint.

## Workflow

Statuses of a ticket, in order:

| Status | Meaning |
|---|---|
| `BACKLOG` | Captured, not yet worked on |
| `DRAFT` | Being written up and shaped (requirements, first ideas) |
| `ANALYSIS` | Being investigated, approach is decided |
| `IN_PROGRESS` | Being implemented |
| `REVIEW` | Waiting for review (human or agent) |
| `DONE` | Finished |

Transitions are **free**: any status can be set from any other. No workflow editor.

Priority: `LOW`, `MEDIUM` (default), `HIGH`, `URGENT`.

A ticket has **exactly one assignee** (or none).

## Screens

Plain, clean, text first, icons only where they help, standard MUI forms. Desktop browser only.

| Screen | Content |
|---|---|
| Login | Login and password |
| Projects | The user's projects as cards of equal size (key, name, start of the description, active sprint), search by key or name, create project |
| Board | Active sprint, one lane per status, cards can be dragged between lanes |
| Backlog | Backlog and planned/active sprints as sections, drag tickets to plan, create and start/complete sprints |
| Epics | List of epics with progress, create epic |
| Tickets | Flat searchable table with filters |
| Ticket detail | Fields (status, assignee, priority, epic, sprint), Markdown description, comments |
| Activity | Recent comments and changes across the project, newest first |
| Project settings | Name, description, members |
| Admin | Users (humans and agents), API tokens |

Description and comments support Markdown with headings, lists, checklists, code blocks, links and tables, edited in a lightweight WYSIWYG editor.

## Typical agent loop

1. A human creates a ticket, writes the description and assigns it to the agent user.
2. The agent asks for its next ticket (`next_ticket`), reads description and comments.
3. The agent works, writes findings and results as comments, and moves the status (for example `ANALYSIS` → `IN_PROGRESS` → `REVIEW`).
4. A human reviews, comments, and sets `DONE` or sends it back.

## GitHub integration

Administrators connect one or more GitHub.com repositories in project settings.
Each connection has its own read-only token. Admins can test access, replace a token,
request a sync, see the last success and errors, and disconnect. Only the server
needs outbound HTTPS. A local installation needs no public URL.

Tsumiki imports all pull requests and checks for changes every minute while running.
Members see linked PRs, draft and merge state and aggregate CI on tickets, plus a
board marker. Keys in the title or source branch link tickets in the configured
project. Removing a key preserves the link. Disconnecting erases the token and
labels retained PRs as disconnected.

After the initial import, a merge into the default branch completes only linked
tickets still referenced at merge and in REVIEW when processed. GitHub controls
who can merge. Historical imports and reconnections never complete tickets.
A built-in GitHub author records links and automatic changes. Manual review and
completion remain available.

No GitHub writes, inbound hooks, GitHub App, OAuth, issue sync, commit lists,
per-check UI or other hosts.

## Non-goals

No dashboards, reports, charts, burndown or velocity. No story points or estimates. No labels, custom fields, components or versions. No attachments. No notifications or email. No roles or permission schemes beyond "member" and "admin". No workflow editor. No mobile layout. No i18n (UI is English). No SSO (local accounts only, for now).
