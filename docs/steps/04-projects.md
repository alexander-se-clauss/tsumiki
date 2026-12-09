# Step 04 – Projects and members

## Goal

Projects with members and the membership-based visibility rules that every later feature relies on.

## Read

`docs/spec/api.md` (Projects and members), `docs/architecture.md` (Authorization model), `docs/spec/data-model.md`.

## Tasks

1. **`ProjectService`** (public) with `ProjectView` and commands: create, get, update, delete, list for actor, list members, add member, remove member.
2. Rules:
   - Create: humans only, key validated against `^[A-Z][A-Z0-9]{1,9}$`, unique (409), creator becomes member.
   - Visibility: members and admins see a project. Everybody else gets `NotFoundException` (404), also for sub-resources.
   - Update: members change name and description; the key is immutable.
   - Delete: admin only, cascades through the database.
   - Members: any member (and admin) can add active users, including agents. Removing a member: in this step just remove the membership. The rule "refused with 409 while the user still has assigned tickets in the project" is added in step 5, once tickets exist.
3. Public helper for other features: `requireMember(Actor, projectKey)` returning the project reference/view, and `isActiveMember(projectKey, userId)` for the assignee check. Other features use these instead of touching the project repository.
4. `ProjectController` in `web` as in the spec.

## Tests

- Create/list/get/update/delete including 404 for non-members, 403 for non-admin delete.
- Duplicate key (409), invalid key (400).
- Member add/remove, idempotent add, agent as member, inactive user rejected.
- Admin sees all projects.

## Acceptance criteria

- All endpoints of the "Projects and members" section of `docs/spec/api.md` behave as specified.
- ArchUnit green, no entity leakage.

## Out of scope

Tickets, sprints, UI.
