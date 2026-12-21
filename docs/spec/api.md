# REST API

Base path `/api`, JSON. Humans use the session cookie, agents use `Authorization: Bearer tsk_...`. The OpenAPI document is served at `/v3/api-docs`, must match this file, and is committed as `docs/spec/openapi.json` (a test keeps both equal).

## Conventions

- Enums are upper-case strings: `TicketType` (`EPIC|TASK|BUG`), `Status` (`BACKLOG|DRAFT|ANALYSIS|IN_PROGRESS|REVIEW|DONE`), `Priority` (`LOW|MEDIUM|HIGH|URGENT`), `SprintState` (`PLANNED|ACTIVE|CLOSED`), `UserType` (`HUMAN|AGENT`).
- `PATCH` is a partial update: absent field = unchanged, `null` = clear (where clearing is allowed).
- Errors: `application/problem+json` (`type`, `title`, `status`, `detail`), validation errors add `errors: { field: message }`. A reference in a request body that is unknown, belongs to another project or breaks a rule (for example `epicKey`, `sprintId`, `assigneeId`, `afterKey`) is a validation error (400 with `errors.<field>`); an unknown or invisible resource in the path is 404.

| Status | Meaning |
|---|---|
| 400 | Validation error or malformed request |
| 401 | Not authenticated |
| 403 | Authenticated but not allowed (for example admin-only action) |
| 404 | Not found, or not visible to the caller |
| 409 | Conflict: stale `version`, duplicate key/login, invalid state transition |
| 503 | A required external resource is unavailable (GitHub encryption key, GitHub itself) |

- Markdown texts (ticket and project `description`, sprint `goal`, comment `body`) have at most 200,000 characters (400 with `errors.<field>`).
- Pages: `{ "items": [...], "page": 0, "size": 50, "total": 123 }`, query params `page` (0-based) and `size` (default 50, max 200; larger: 400).
- Ticket keys look like `APP-42` and are globally unique.

## Views

```jsonc
// UserRef
{ "id": 1, "login": "alex", "name": "Alex", "type": "HUMAN" }

// UserView (adds admin and active)
{ "id": 1, "login": "alex", "name": "Alex", "type": "HUMAN", "admin": true, "active": true }

// ProjectView
{ "key": "APP", "name": "My App", "description": "...", "createdAt": "..." }

// SprintView
{ "id": 5, "name": "Sprint 3", "goal": "...", "startDate": "2026-12-14", "endDate": "2026-12-28", "state": "ACTIVE" }

// TicketSummary
{ "key": "APP-42", "type": "TASK", "title": "...", "status": "ANALYSIS", "priority": "MEDIUM",
  "assignee": UserRef | null, "epic": { "key": "APP-7", "title": "..." } | null,
  "sprintId": 5 | null, "sortOrder": 3000.0, "version": 4, "updatedAt": "...",
  "pullRequestState": "OPEN" | "MERGED" | "CLOSED" | null,
  "checklist": { "done": 3, "total": 7 } | null /* task list items (- [ ] / - [x]) of the description outside code fences, null without items */ }

// TicketDetail = TicketSummary + 
{ "description": "markdown", "reporter": UserRef, "createdAt": "...", "commentCount": 3,
  "pullRequests": PullRequestView[],
  "progress": { "done": 2, "total": 5 } /* only for EPIC, else null */ }

// CommentView
{ "id": 11, "ticketKey": "APP-42", "kind": "USER", "author": UserRef, "body": "markdown",
  "createdAt": "...", "updatedAt": "..." }

// ActivityItem
{ "ticket": { "key": "APP-42", "type": "TASK", "title": "..." }, "comment": CommentView }

// TokenView (never contains the secret)
{ "id": 3, "name": "claude-code laptop", "prefix": "tsk_a1b2c3", "createdAt": "...", "lastUsedAt": "..." | null, "revoked": false }
```

## Auth

| Method and path | Description |
|---|---|
| `POST /api/auth/login` `{login, password}` | Starts a session. Returns `UserView`. 401 on wrong credentials or inactive user. |
| `POST /api/auth/logout` | Ends the session. 204. |
| `GET /api/auth/me` | The current user (`UserView`). Works with session and bearer token. |
| `POST /api/auth/password` `{currentPassword, newPassword}` | Change own password (humans). 204. 403 for agents, 400 with `errors.currentPassword` if the current password is wrong. |

- Session requests (browser) need CSRF protection, including the login itself: every response sets the cookie `XSRF-TOKEN`, and the client sends its value back in the header `X-XSRF-TOKEN` on `POST`, `PATCH`, `PUT` and `DELETE`. A client gets the cookie with any first request, for example `GET /api/auth/me` (401 before login). Login starts a new session and issues a new token, logout removes the token. Missing or wrong token: 403.
- Bearer requests need no CSRF token. A request with an invalid bearer token is answered with 401, even if it also carries a valid session.
- The session holds only the user id. Every request reloads the user, so a deactivated user's session stops working with the next request (401).

## Users and tokens

| Method and path | Who | Description |
|---|---|---|
| `GET /api/users?includeInactive=false` | any user | List users as `UserView` (used for pickers and admin list). |
| `POST /api/users` `{login, name, type, password?}` | admin | Create user. `HUMAN` needs `password`, `AGENT` must not have one. Optional `admin` (humans only). |
| `PATCH /api/users/{id}` `{name?, active?, admin?, password?}` | admin | Update user. Absent or `null` fields stay unchanged (none can be cleared). Deactivating a user blocks login and makes their tokens unusable (tokens are kept and work again on reactivation). `admin: true` or a `password` for an agent: 400. An admin cannot deactivate themselves or remove their own admin flag: 409. |
| `GET /api/users/{id}/tokens` | admin | List `TokenView`s (including revoked ones), oldest first. |
| `POST /api/users/{id}/tokens` `{name}` | admin | Create a token for any user (human or agent, also inactive). 201. Response `{ "token": "tsk_...", "view": TokenView }`. **The secret is only returned here.** |
| `DELETE /api/tokens/{id}` | admin | Revoke token. 204, also if it is already revoked. 404 for an unknown id. |

Passwords have 8 to 72 bytes (BCrypt limit). Logins are unique ignoring case (409). `POST /api/users` answers 201.

## Projects and members

"Member" includes admins: an admin has full member rights in every project, without being a member.

| Method and path | Who | Description |
|---|---|---|
| `GET /api/projects` | any | Projects the caller is a member of (admin: all), ordered by key. |
| `POST /api/projects` `{key, name, description?}` | human | Create; the creator becomes member. 201. Key matches `^[A-Z][A-Z0-9]{1,9}$` (400). 409 if key exists. Agents: 403. |
| `GET /api/projects/{key}` | member | `ProjectView`. |
| `PATCH /api/projects/{key}` `{name?, description?}` | member | Absent or `null` fields stay unchanged; `""` clears the description. The key cannot change. |
| `DELETE /api/projects/{key}` | admin | Deletes the project with all its data. 204. A member who is not admin gets 403. |
| `GET /api/projects/{key}/members` | member | List `UserView`s, including deactivated users, ordered by login. |
| `PUT /api/projects/{key}/members/{userId}` | member | Add member (idempotent, humans or agents). 204. 404 for an unknown user, 400 (`errors.userId`) for a deactivated one. |
| `DELETE /api/projects/{key}/members/{userId}` | member | Remove member. 204, also if the user is not a member. 409 if the user still has assigned tickets in the project. |

## Tickets

| Method and path | Description |
|---|---|
| `GET /api/projects/{key}/tickets` | List `TicketSummary` (page). Filters below. |
| `POST /api/projects/{key}/tickets` | Create. Returns `TicketDetail`, 201. |
| `GET /api/tickets/{ticketKey}` | `TicketDetail`. |
| `PATCH /api/tickets/{ticketKey}` | Update. Returns `TicketDetail`. |
| `POST /api/tickets/{ticketKey}/move` | Planning and board drag and drop. Returns `TicketDetail`. |
| `DELETE /api/tickets/{ticketKey}` | Delete ticket with its comments. 204. |
| `GET /api/tickets/next` | Next ticket for the caller (agent helper). 204 if none. |
| `GET /api/projects/{key}/epics` | Epics with progress: `TicketDetail`s of type `EPIC` with an empty `description` (`""`), sorted by `sortOrder`. Epics without tickets have `progress` `{done: 0, total: 0}`. |

**List filters** (all optional, combined with AND): `type`, `status` (repeatable), `assignee` (user id, `me` or `none`), `epic` (ticket key or `none`), `sprint` (sprint id, `backlog` or `active`), `q` (case-insensitive substring in title or description; a plain number such as `42` or a key of the project such as `demo-42`, any case, also matches that ticket), `sort` (`order` default = `sortOrder` asc, `updated` = `updatedAt` desc, `priority` = urgent first, then `sortOrder`), `page`, `size`. An unknown `epic` key or `sprint=active` without an active sprint matches nothing.

**Create body**: `{ type, title, description?, status?, priority?, assigneeId?, epicKey?, sprintId? }`. Defaults: status `BACKLOG`, priority `MEDIUM`, no assignee. The caller is the reporter. The ticket is appended to the end of its context (backlog or sprint).

**Patch body**: `{ title?, description?, status?, priority?, assigneeId?, epicKey?, sprintId?, version? }`. `assigneeId`, `epicKey` and `sprintId` accept `null` to clear. Changing `sprintId` through patch appends the ticket to the end of the target context. If `version` is given and differs from the stored one: 409.

**Move body**: `{ sprintId, status?, afterKey? }`
- `sprintId` is required: a sprint id, or `null` for the backlog.
- `status` optional: set the status in the same call (board lanes).
- `afterKey` optional: place the ticket directly after this ticket in the target context (400 if it is not there). Absent or `null` places it at the top.
- The new `sortOrder` is the midpoint between `afterKey` and the following ticket (`afterKey` + 1000 at the end, first − 1000 at the top). If the gap falls below `1e-6`, the context is renumbered in steps of 1000 first.

**Next**: `GET /api/tickets/next?project=APP&status=ANALYSIS&status=IN_PROGRESS` returns the first ticket assigned to the caller, ordered by priority (urgent first), then `sortOrder`, optionally restricted to a project. Epics are never returned. By default it returns tickets in `DRAFT`, `ANALYSIS` or `IN_PROGRESS`, and `BACKLOG` tickets in the active sprint of their project (planned and ready); `REVIEW` and `DONE` are skipped. An explicit `status` list replaces this default by a plain status filter (e.g. `status=REVIEW` for a reviewing agent). Returns `TicketDetail`.

**System comments**: the service appends one `SYSTEM` comment authored by the actor per real change of status, assignee, epic or sprint (through patch or move), with exactly these texts:

| Change | Text |
|---|---|
| Status | `Status: ANALYSIS → IN_PROGRESS` |
| Assignee (logins, `none` when unset) | `Assignee: none → claude-code`, `Assignee: alex → claude-code`, `Assignee: alex → none` |
| Epic (keys, `none` when unset) | `Epic: none → APP-7`, `Epic: APP-7 → APP-9`, `Epic: APP-7 → none` |
| Sprint | `Moved to sprint "Sprint 3"`, `Moved to backlog` |

Completing or deleting a sprint moves tickets in the same way (see Sprints) and logs the same sprint texts.

## Comments

| Method and path | Description |
|---|---|
| `GET /api/tickets/{ticketKey}/comments` | All comments, oldest first (`CommentView[]`). |
| `GET /api/projects/{key}/activity?page=&size=` | Activity log: the `USER` and `SYSTEM` comments of all tickets of the project, newest first (page of `ActivityItem`). |
| `POST /api/tickets/{ticketKey}/comments` `{body}` | Add a `USER` comment. 201. |
| `PATCH /api/comments/{id}` `{body}` | Edit own `USER` comment. |
| `DELETE /api/comments/{id}` | Delete own `USER` comment (admin: any `USER` comment). 204. |

`body` must not be blank (400). Editing someone else's comment, deleting it as a non-admin, and editing or deleting a `SYSTEM` comment: 403.

## Sprints

| Method and path | Description |
|---|---|
| `GET /api/projects/{key}/sprints?state=` | List `SprintView`s (optionally filtered by state). Order: active first, then planned by start date, then closed (newest first). |
| `POST /api/projects/{key}/sprints` `{name, goal?, startDate?, endDate?}` | Create in state `PLANNED`. |
| `PATCH /api/sprints/{id}` `{name?, goal?, startDate?, endDate?}` | Update (not for `CLOSED`: 409). Absent or `null` `name`/`goal` stay unchanged, `""` clears the goal; `null` clears a date. |
| `POST /api/sprints/{id}/start` | `PLANNED` → `ACTIVE`; a missing `startDate` is set to today, a planned one is kept. 409 if another sprint is active. |
| `POST /api/sprints/{id}/complete` `{moveOpenTo}` | `ACTIVE` → `CLOSED`. Tickets with status other than `DONE` move to `moveOpenTo` (required string): `"BACKLOG"` or the id of a `PLANNED` sprint of the same project (`"7"`; a JSON number is accepted too), anything else is 400 (`errors.moveOpenTo`). They are appended to the end of the target in their order, each with a system comment. `DONE` tickets stay in the closed sprint. A missing `endDate` is set to today. |
| `DELETE /api/sprints/{id}` | Only `PLANNED`. Its tickets return to the end of the backlog, each with the system comment `Moved to backlog`. 204. |

- `POST` answers 201. A state transition from the wrong state (start a sprint that is not `PLANNED`, complete one that is not `ACTIVE`, delete one that is not `PLANNED`) is 409.
- `endDate` before `startDate` in create or update: 400 (`errors.endDate`). If the date set to today by start or complete would be on the wrong side of the planned other date: 409.

## Health

`GET /actuator/health` (unauthenticated) for the container health check.

## GitHub repositories

All paths below are relative to `/api/projects/{key}/github`. Admin only, including
test and manual sync. Use normal authentication and CSRF. Return 401 for anonymous
requests, 404 for invisible projects or foreign IDs and 403 for visible projects
without admin rights. The protected GitHub author is excluded from user lists
and management, including token creation. It appears in comment author references.

| Method and path | Request | Success |
|---|---|---|
| GET /repositories | — | 200 `{configured: boolean, repositories: ConnectionView[]}` including disconnected rows |
| POST /repositories/test | `{repository, token}` | 200 `{repository}` after read probes, no persistence |
| POST /repositories | `{repository, token}` | 201 ConnectionView or 200 on reconnect |
| PUT /repositories/{id}/token | `{token}` | 200 ConnectionView after validating the same active repository |
| POST /repositories/{id}/sync | — | 202 queued or already running; 409 disconnected, 503 without a usable key |
| DELETE /repositories/{id} | — | 204 disconnect, retain history |

`ConnectionView` contains local `id`, canonical `repository`, `state`
(DISCONNECTED, SYNCING while a run is in progress, else ERROR, IMPORTING until the
first full import completes, CONNECTED), nullable `lastSuccessAt`,
`nextAttemptAt` and `errorCode` (CREDENTIALS, ACCESS, RATE_LIMIT, NETWORK,
UPSTREAM, KEY or IDENTITY). Use UTC instants. `configured` indicates a usable
server key. Never expose token material or upstream error bodies.

Accept exactly two ASCII path segments (owner and repository, letters, digits,
hyphen, underscore or dot, excluding dot segments). Reject blank tokens.
Validate metadata and PR read access on test and again before saving:
`GET /repos/{owner}/{repo}` (ID, canonical name, default branch) and `GET .../pulls?state=all&per_page=1`.
Check runs are not validated: fine-grained tokens have no permission for them, and
access to those of private repositories is unverified.
Redirects (renamed repositories) are not followed and count as missing access.
Reject invalid inputs or access with sanitized 400, duplicate active connection,
identity mismatch or inactive sync/rotation with 409, unavailable key or transient
upstream failure with 503. Failed validation preserves the prior connection.
Listing and disconnect still work without a key. Connect, reconnect and token
replacement make the connection due at once (`nextAttemptAt` = now). The write after
the GitHub check locks the row and rechecks its generation; a concurrent disconnect
or replacement wins with 409. On reconnect mark retained
snapshots connected again after successful import. Manual sync makes the connection
due now, also when it is paused or backing off, except before a pending GitHub rate
limit deadline.

Connecting reconnects the row with the same GitHub repository ID, else it creates
one. Another repository ID connected under the same name is an identity mismatch
(409); a disconnected one does not block. So after IDENTITY (repository deleted and
recreated, or replaced under the same name) disconnect, then connect the name again:
the new repository gets its own row (201) and a full import, while the pull requests
of the old one keep their links and stay disconnected.

## GitHub synchronization

1. On connect or reconnect import every page of open, closed and merged PRs.
   Read repository metadata for identity and default branch. Use GitHub REST
   `GET /repos/{owner}/{repo}/pulls?state=all&sort=updated&direction=desc&per_page=100`.
   Follow pagination through the last page. For incremental runs stop only
   after crossing the prior successful scan's start time, including equal
   timestamps. Use GitHub server time and overlap a timestamp boundary.
   Repeat incomplete scans safely. Advance the cursor only on complete scans.
   The cursor is GitHub's `Date` of the scan's first response. The first
   successful full import sets the automation baseline to completion time (the
   `Date` of its last response). Restart keeps both timestamps. A successful run
   makes the connection due again after 60 seconds. Retry failures per
   [architecture](../architecture.md): rate limits, network and server errors back
   off; rejected tokens, missing access, an unusable key and a changed repository ID
   pause until the token is replaced or a sync is requested.
2. Map non-null `merged_at` to MERGED, otherwise use OPEN or CLOSED. Read
   title, draft, number, head.ref, head.sha, base.ref and updated_at. Extract
   distinct case-insensitive `\b[A-Za-z][A-Za-z0-9]{1,9}-[1-9][0-9]{0,8}\b`
   matches from title and head.ref, uppercase with Locale.ROOT and ignore unknown
   or other-project keys. Update existing snapshots even when no keys remain.
   Ignore older snapshots. A new link logs exactly one SYSTEM comment
   `Pull request linked: owner/repo#12`. Retain old links.
3. On first observation of MERGED (including a PR created and merged between
   polls), require a completed baseline, merged_at strictly after it, and
   base.ref equal to the repository default branch. Use only keys in this
   merged snapshot. For each matching ticket still in REVIEW, apply DONE via
   normal status logic and log both `Status: REVIEW → DONE` and
   `Pull request merged: owner/repo#12` as GitHub SYSTEM comments. Commit
   snapshot, links and changes together. Never replay a merge on edits, retries
   or later ticket changes. Trust GitHub merge permissions. Polling observes
   title and default branch at discovery. Edits before the poll can obscure
   their exact values at merge time.
4. For linked PRs read all pages of `GET /repos/{owner}/{repo}/commits/{head_sha}/check-runs?filter=latest&per_page=100`.
   Refresh open heads even when PR metadata is unchanged. Fetch on import,
   head change and closure, and revisit pending closed heads until settled.
   Read checks after the PR scan is stored: a failed fetch fails the run with the
   retry rules of step 1, but keeps the advanced cursor and baseline.
   Share results for identical repository and SHA within a run. Discard stale
   responses after head changes. Clear old results to NONE on a new SHA.
   A failed fetch keeps the last same-SHA result and retries. No runs, or
   a commit GitHub no longer knows (422), means NONE. Any completed conclusion
   outside success, skipped or neutral means FAILURE. Otherwise any unfinished
   run means PENDING, else SUCCESS.
   This covers GitHub Checks only. Legacy commit statuses are outside scope.

### Pull request views

`PullRequestView` contains `repository` (owner/name), `number` (integer),
`url` (https://github.com/{owner}/{repo}/pull/{number}), `title`, `state`
(OPEN, MERGED or CLOSED), `draft` (boolean), `headRef`, `checks` (above),
`disconnected` (boolean) and `updatedAt` (UTC instant). Show Draft only for
open drafts. Return [] when empty. Order open first, then descending number,
then repository ascending. Summary priority is OPEN > MERGED > CLOSED > null,
including retained links. Load by ticket IDs in bulk, reusing detail rows for
summaries. No GitHub calls on reads or per-ticket queries.
