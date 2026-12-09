# Step 12 – Epics, project settings and admin UI

## Goal

The remaining screens: epics, project settings with members, and the admin area for users, agents and API tokens.

## Read

`docs/product.md` (Screens), `docs/spec/api.md` (Epics, Projects/members, Users and tokens), `docs/agent-guide.md` (from step 7).

## Tasks

1. **Epics tab** `/p/:key/epics`: list of epics with key, title, status, priority, progress bar with "x of y done", assignee. "Create epic" (reuses the create ticket dialog with type fixed to `EPIC`). Click opens the epic detail (step 9 shows its tickets). Optional expand row showing the epic's tickets.
2. **Project settings** `/p/:key/settings`: edit name and description, member list (deactivated members marked as such) with add (user select, active humans and agents) and remove (show the server's 409 message when the member still has assigned tickets). Admins additionally see "Delete project" with a type-the-key-to-confirm dialog.
3. **Admin area** `/admin/users` (admins only, otherwise 404 page):
   - User table (login, name, type with human/agent icon, admin, active) with create user dialog (human: login, name, password; agent: login, name), edit (name, active, admin for humans, password reset for humans).
   - Per user a **Tokens** panel: list (name, prefix, created, last used, revoked), "Create token" (name) showing the secret **once** in a copyable field with a clear warning, revoke with confirmation. For agent users include a hint with the `claude mcp add ...` command from `docs/agent-guide.md`, token masked as placeholder.
4. Navigation: Epics and Settings tabs enabled, "Admin" visible in the user menu for admins only.

## Tests

- Epic progress rendering and create epic.
- Member add/remove including the 409 message.
- Admin: create agent and human, create token (secret visible only right after creation, not after reload), revoke token.
- Non-admin cannot reach `/admin/users`.

## Acceptance criteria

- A fresh instance can be fully set up through the UI: create agent user, create token, create project, add members, create epics, plan and run a sprint.

## Out of scope

User deletion (users are only deactivated), audit logs, roles.
