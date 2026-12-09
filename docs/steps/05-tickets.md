# Step 05 – Tickets API

## Goal

Create, read, update, delete, list, order and move tickets, including keys, filters, optimistic locking, the "next ticket" helper and automatic system comments.

## Read

`docs/spec/api.md` (Tickets, OpenAPI document), `docs/spec/data-model.md` (rules not expressible in SQL), `docs/product.md` (workflow), `docs/architecture.md` (Concurrency and ordering).

## Tasks

1. **`TicketService`** (public, package `ticket`) with `TicketSummary`/`TicketDetail` views and commands: create, get, update, delete, list (with filter record), move, next.
2. **Create**: membership check, ticket number from the project counter with an atomic `update ... returning` (native query, commented), reporter = actor, defaults as in the spec, `sort_order` appended to the end of the target context (backlog or given sprint).
3. **Validation rules** (all from the spec): epic must be an `EPIC` of the same project, epics have no epic and no sprint, sprint belongs to the same project and is not `CLOSED`, assignee is an active member, `type` is immutable, title 1–200 chars.
4. **Update (PATCH)**: partial semantics (absent vs `null`, use a small wrapper/`Optional`-like approach so clearing works), optional `version` check (409 on mismatch), changing `sprintId` appends to the target context.
5. **Move**: as specified (`sprintId` required, optional `status`, optional `afterKey`). Compute `sort_order` as the midpoint between the `afterKey` ticket and the next ticket in the target context (or before the first ticket for top placement). If the gap gets smaller than `1e-6`, renumber the context in steps of 1000 within the same transaction and retry the computation.
6. **System comments**: when status, assignee, epic or sprint change (via patch or move), add a `SYSTEM` comment in the same transaction with the exact texts from the spec. Only for real changes.
7. **List**: all filters from the spec, sorting, paging, `q` as case-insensitive substring in title and description. Implement with JPA Specifications or a small query builder, avoid N+1 (fetch assignee and epic data efficiently).
8. **Detail**: `commentCount`, epic `progress` (done/total of tickets with this epic), reporter.
9. **Delete**: members can delete tickets; comments cascade.
10. **Next**: as specified (priority order, then `sortOrder`; default statuses exclude `BACKLOG` and `DONE`), 204 when nothing is found.
11. `TicketController` in `web`. Also wire the project-member removal check from step 4 (members with assigned tickets cannot be removed): `ProjectService` publishes a `MemberRemovingEvent` that `TicketService` handles and vetoes (no service cycle, see `docs/architecture.md`).
12. **OpenAPI document** for all endpoints so far (auth, users, tokens, projects, tickets):
    - Security schemes for the bearer token and the session cookie.
    - Real status codes: 201, 204, and the problem-details error responses from the spec.
    - Required vs optional fields, and a short note on PATCH semantics (absent = unchanged, `null` = clear).
    - Use springdoc/Swagger annotations only where the generated document is wrong. No Swagger UI.
    - Commit the document as `docs/spec/openapi.json` (pretty-printed, stable order).

## Tests

- Key generation is sequential and race-free (parallel creation test with several threads, no duplicates, no gaps).
- Each validation rule, including cross-project epic/sprint/assignee attempts and non-member access (404).
- Patch semantics: set, clear (`null`), untouched; stale `version` returns 409; no `version` means last write wins.
- Move: between sprints, to backlog, with and without `afterKey`, status change in one call, renumbering when gaps collapse (force with repeated moves).
- System comments appear exactly for real changes, with the specified texts.
- List filters, `me`/`none`/`active`/`backlog` shortcuts, paging, sorting, `q`.
- Next: priority order, status restriction, empty result.
- Authorization via both session and bearer token.
- OpenAPI snapshot: the generated `/v3/api-docs` equals `docs/spec/openapi.json`. On failure the message says how to regenerate the file.

## Acceptance criteria

- Every endpoint of the "Tickets" section in `docs/spec/api.md` behaves as specified, except the epics listing (`GET /api/projects/{key}/epics`), which is step 6.
- `GET /v3/api-docs` documents all endpoints so far with accurate schemas, status codes and security, and matches the committed `docs/spec/openapi.json`.
- `verify` green.

## Out of scope

Comment endpoints, sprint endpoints (the move/patch only reference existing sprint rows, which tests create through the repository or a test helper), UI.
