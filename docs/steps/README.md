# Implementation steps

**All steps are complete.** This list is the history of how the base was built. New work is tracked as tickets in Tsumiki itself (project `DEMO`); see "How to work" in `AGENTS.md`.

Work through the steps in order. Each step is small enough for one focused session and ends with a green build. Tick the box when the acceptance criteria are met. Rules for working are in `AGENTS.md`.

Steps 1 to 6 build the complete backend, step 7 adds the MCP adapter (so agents can already use the tool while the UI is built), steps 8 to 12 build the frontend, step 13 polishes and packages, step 14 redesigns the UI.

- [x] [01 Project skeleton](01-skeleton.md)
- [x] [02 Database schema and persistence](02-schema.md)
- [x] [03 Authentication, users and API tokens](03-auth-users.md)
- [x] [04 Projects and members](04-projects.md)
- [x] [05 Tickets API](05-tickets.md)
- [x] [06 Comments, epics and sprints API](06-comments-sprints.md)
- [x] [07 MCP adapter and agent guide](07-mcp.md)
- [x] [08 Frontend foundation](08-frontend-foundation.md)
- [x] [09 Tickets UI](09-tickets-ui.md)
- [x] [10 Backlog and sprints UI](10-backlog-sprints-ui.md)
- [x] [11 Board](11-board.md)
- [x] [12 Epics, project settings and admin UI](12-epics-settings-admin.md)
- [x] [13 Polish and release](13-polish-release.md)
- [x] [14 UI redesign](14-ui-redesign.md)

## Step file format

Each step lists: **Goal**, **Read**, **Tasks**, **Tests**, **Acceptance criteria** and **Out of scope**. The referenced specs in `docs/spec/` are binding. If a spec turns out to be wrong, fix the spec as part of the same step.
