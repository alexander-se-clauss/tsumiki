# Architecture

## Overview

One deployable: a Spring Boot application that serves the REST API, the MCP endpoint and the built React frontend (static resources). One PostgreSQL database. The browser and agents talk to the same API.

```
Browser (React SPA) ──┐
                      ├──> Spring Boot app ──> PostgreSQL
Agents (REST / MCP) ──┘     web | mcp
                            services (project, ticket, sprint, user, auth)
```

## Tech stack

| Layer | Choice |
|---|---|
| Backend | Java 21, Spring Boot 4.x (latest stable), Spring MVC, Spring Data JPA, Spring Security, Bean Validation, Lombok |
| Database | PostgreSQL, Flyway migrations |
| API docs | springdoc-openapi (`/v3/api-docs`), snapshot committed as `docs/spec/openapi.json`; nullable view/command fields carry JSpecify `@Nullable` (comes with Spring) |
| MCP | Official MCP Java SDK (`io.modelcontextprotocol.sdk:mcp`), stateless Streamable HTTP servlet transport |
| Backend tests | JUnit 5, Testcontainers (PostgreSQL), ArchUnit |
| Frontend | React, TypeScript (strict, 6.0 until typescript-eslint supports 7), Vite, MUI + MUI icons, Redux Toolkit with RTK Query, React Router |
| Frontend extras | `@hello-pangea/dnd` (drag and drop), `@mdxeditor/editor` (Markdown editing), `react-markdown` + `remark-gfm` (Markdown rendering) |
| Frontend API | `@rtk-query/codegen-openapi` (dev): RTK Query endpoints and types generated from `docs/spec/openapi.json` |
| Frontend tests | Vitest, Testing Library, MSW (network mocks at the fetch level); Playwright for the end-to-end smoke test against a running instance |
| Build | Maven (wrapper in `backend/`), `frontend-maven-plugin` builds the SPA and packs it into the jar |
| Run | `Dockerfile` (multi-stage) and `compose.yaml` (app + db) |

Anything else needs a reason and a note in this file.

## Repository layout

```
tsumiki/
  backend/            Maven project (Spring Boot)
  frontend/           Vite project (React)
  docs/               product, architecture, conventions, spec/, steps/
  Dockerfile
  compose.yaml
  AGENTS.md  CLAUDE.md  README.md
```

## Backend structure

Packages by feature under `dev.tsumiki`:

```
common/    Actor, exceptions (NotFound, Conflict, Forbidden, Validation), clock
user/      UserService, UserView, commands; entity + repository (package-private)
auth/      security config, session login, bearer token filter, ApiTokenService; token entity + repository (package-private)
project/   ProjectService, members; entity + repository (package-private)
ticket/    TicketService, CommentService, views, commands; entities + repositories (package-private)
sprint/    SprintService; entity + repository (package-private)
web/       REST controllers, request DTOs, exception handler, SPA forwarding
mcp/       MCP tools in plain Java; mcp/adapter/ wires them into the MCP SDK (optional, switch: tsumiki.mcp.enabled)
github/    repository connections, credential encryption, outbound REST client and polling jobs
seed/      demo data for local development, only with the `dev` profile (public services only)
```

### Layering and boundaries

- **Services** are the only public API of a feature. They take an `Actor` (id, login, type, admin) as first parameter, perform authorization (project membership), run in a transaction and return immutable **view records**. Input comes as **command records**.
- **Entities and repositories are package-private** to their feature. Cross-feature access goes through the other feature's public service.
- **Feature dependencies point one way**: `ticket` → `project`, `sprint`, `user`; `sprint` → `project`; `project` → `user`. No service cycles. Where a feature must react to another one's change (for example "a member with assigned tickets cannot be removed", "completing a sprint moves its open tickets"), the lower feature publishes a synchronous Spring application event (`MemberRemovingEvent`, `SprintCompletingEvent`, `SprintDeletingEvent`) inside its transaction and the higher feature handles it with `@EventListener`; a listener may veto by throwing (for example `ConflictException`).
- Entities reference other rows **by id only** (`Long projectId`, `Long epicId`, ...), no JPA associations. Shared enums needed below the features (`UserType`) live in `common`.
- `web` and `mcp` are **adapters**: they translate HTTP/MCP into service calls and must not touch entities or repositories.
- **`mcp` is isolated and replaceable**: nothing outside `mcp` may depend on it, it only uses public services, views and commands, and it is switched off with `tsumiki.mcp.enabled=false`. Another adapter (for example a CLI) could be added the same way.
- ArchUnit tests enforce these rules (see step 1 for the skeleton, extended per step):
  1. `..web..` and `..mcp..` must not depend on `..repository..`/entity classes.
  2. No class outside `..mcp..` depends on `..mcp..`.
  3. Feature packages must not depend on `..web..` or `..mcp..`.
  4. Entities and repositories are only accessed from their own feature package.

### Authorization model

- Admin (`admin = true`, humans only): manage users, delete projects, see all projects, full member rights in every project.
- Project member: full project access except admin-only repository configuration and sync controls.
- Everyone else: no access. Resources of projects the actor cannot see answer **404**, not 403.
- Assignees must be active members of the ticket's project.

### Authentication

- **Humans**: `POST /api/auth/login` creates a server session (cookie `JSESSIONID`, HttpOnly, SameSite=Lax, `Secure` behind HTTPS via `SERVER_SERVLET_SESSION_COOKIE_SECURE=true`) with a new session id. CSRF protection with the cookie/header pattern (`XSRF-TOKEN` / `X-XSRF-TOKEN`) as in Spring Security's SPA recipe; it also covers the login, and the cookie is set on every response. The session stores only the user id: every request reloads the user, so deactivation and admin changes take effect immediately.
- **Agents**: `Authorization: Bearer tsk_...`. Tokens are random, shown once, stored as SHA-256 hash, revocable. Bearer requests are stateless and exempt from CSRF.
- Both paths yield the same `Actor`. `/api/**` and `/mcp/**` require authentication; unauthenticated requests get a JSON 401, never a redirect. `/mcp/**` accepts bearer tokens only (sessions are ignored there), so it is exempt from CSRF.
- Passwords: BCrypt, minimum length 8.
- First start: an admin is created from `TSUMIKI_ADMIN_LOGIN` and `TSUMIKI_ADMIN_PASSWORD` if the user table is empty.

### GitHub polling (DEMO-41)

- Treat `github` as a feature with a private outbound client. `web` calls its public
  admin service. `github` calls public `project`, `ticket` and `user` services.
  Add it to the ArchUnit feature rules and prohibit reverse dependencies from
  those three features. Keep HTTP payloads, scheduling and secrets inside
  `github`. Ticket reads use local PR snapshots only. No new dependencies.
- Use normal session security and CSRF. Check admin rights and project ownership
  before any remote call. Only accept owner/name segments. Build paths under
  `https://api.github.com` with Spring RestClient, bounded timeouts and no
  redirects. Send bearer credentials only to that origin. Construct pagination
  locally. Validate repository identity on every run. Use a fine-grained PAT
  restricted to the repository with Metadata and Pull requests read access. Check
  runs are read with the same token: GitHub has no Checks permission for these
  tokens, and access to check runs of private repositories is unverified.
- `TSUMIKI_GITHUB_ENCRYPTION_KEY` is a Base64-encoded random 32-byte key kept
  outside the database and backed up separately. Use JCA AES-256-GCM, a fresh
  random 12-byte nonce per write, 128-bit tag and project ID plus GitHub repository
  ID as authenticated data. Never log tokens, headers, raw responses or secret
  DTOs. Missing or invalid key disables credential use and polling without
  breaking startup or history. Decryption failure pauses that connection until
  recovery or replacement. Never silently generate a replacement key.
- The GitHub author is an internal identity only. Create it lazily after admin
  bootstrap. Never grant admin rights, project membership, login or API tokens.
  Only the internal sync path can request its attribution. Scope writes by
  connection and project, recheck the active connection generation under lock
  in each write transaction, then use the normal ticket status and audit logic.
  Never accept an author or arbitrary ticket status from GitHub.
- Spring scheduling scans due connections at startup and at least every minute.
  Wake it on connect, reconnect, token replacement and manual sync. Serialize
  work per connection, coalesce requests and keep HTTP outside transactions.
  Disconnect invalidates queued and in-flight work before further writes.
  Retry transient failures after 1, 2, 4, 8 then 15 minutes maximum. Respect
  longer GitHub Retry-After or rate reset deadlines even for manual requests.
  Pause invalid credentials until corrected. Keep prior data and expose only
  sanitized error categories. Reset backoff on success. See the [sync contract](spec/api.md#github-synchronization).

### Concurrency and ordering

- Tickets carry a `version` (JPA `@Version`). `PATCH` accepts an optional `version`; if given and stale the API answers **409**. Without it, last write wins (convenient for agents).
- Ticket numbers: `update project set ticket_counter = ticket_counter + 1 ... returning` inside the creating transaction (race-free).
- Ordering uses `sort_order` (double). The order is per context, where a context is a sprint or the backlog of a project. Moving places a ticket between two neighbours (midpoint); if the gap becomes too small the context is renumbered.

### API conventions

- JSON over HTTP, base path `/api`. Details in `docs/spec/api.md`.
- Errors use RFC 7807 problem details (`application/problem+json`) with an `errors` map for validation problems.
- Tickets are addressed by key (`/api/tickets/APP-42`). The key is globally unique.
- No HATEOAS, no API versioning in the path for now.
- Timestamps in ISO-8601 UTC.

## Frontend structure

```
frontend/src/
  app/         store, theme, router, hooks
  api/         RTK Query base API (credentials, CSRF header, 401 handling), generated or typed endpoints, tag definitions
  features/    auth, projects, tickets, epics, sprints, backlog, board, activity, admin  (components + slices per feature)
  components/  shared: MarkdownEditor, MarkdownView, StatusChip, PriorityIcon, UserSelect, ConfirmDialog, ...
```

- **Server state only in RTK Query.** Redux slices hold UI state only (filters, selected sprint, dialogs).
- Cache invalidation by tags (`Me`, `User`, `Project`, `Member`, `Ticket`, `Comment`, `Sprint`). Lists poll every 15 seconds while the tab is visible (`listPolling`: `pollingInterval` with `skipPollingIfUnfocused`, driven by `setupListeners`) so humans see agent changes without websockets.
- API endpoints and types are generated from the committed OpenAPI document with `@rtk-query/codegen-openapi` (`frontend/openapi-config.json`, `npm run api:generate`, no running backend needed) into `src/api/generated.ts`, which is committed and never edited by hand. Rerun the script whenever `docs/spec/openapi.json` changes. The operation ids (controller method names, unique across controllers) become the hook names, for example `listProjects` → `useListProjectsQuery`.
- `src/api/api.ts` adds the cache tags to the generated endpoints and re-exports hooks and types; features import from there only. `src/api/baseApi.ts` holds the base query: session cookie, `X-XSRF-TOKEN` header on mutating requests, array query params as repeated keys (`status=A&status=B`), and on an unexpected 401 it resets the API state, so `me` fails and the protected routes redirect to `/login`.
- Styling with MUI components and the `sx` prop, one theme in `app/theme.ts`. No custom CSS framework.
- Dev: Vite on :5173 proxies `/api` and `/mcp` to :8080. Prod: the SPA is served by Spring Boot; non-`/api`, non-`/mcp` paths forward to `index.html`.

## Build and deployment

- `./backend/mvnw -f backend package` builds the frontend (`frontend-maven-plugin`, working directory `../frontend`), copies `dist` into the jar's static resources and produces one executable jar.
- `Dockerfile`: stage 1 builds with Maven (incl. Node), stage 2 runs on a slim JRE image (Alpine) as a non-root user, with a `HEALTHCHECK` on `/actuator/health`.
- `compose.yaml`: `db` (postgres, named volume `db-data`, published on localhost only) and `app`. For local development only `db` is started.
- Configuration through environment variables (Spring's relaxed binding): `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `TSUMIKI_ADMIN_LOGIN`, `TSUMIKI_ADMIN_PASSWORD`, `TSUMIKI_MCP_ENABLED`, `TSUMIKI_GITHUB_ENCRYPTION_KEY`, `SERVER_SERVLET_SESSION_COOKIE_SECURE` (also sets `Secure` on the XSRF cookie), `SPRING_PROFILES_ACTIVE`. The README lists them.
- Health: `/actuator/health` (only health exposed).
- Security headers (Spring Security): a Content-Security-Policy for the bundled SPA (scripts from the own origin only; inline styles for emotion; `https:` images for Markdown), `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: same-origin`.
- Graceful shutdown is Spring Boot's default (30 s per phase); the container gets 40 s before it is killed.
- Profile `dev`: seeds a demo project once (`DevSeedData`). It is never active unless set explicitly.

## Decisions

| Decision | Reason |
|---|---|
| Epics are tickets of type `EPIC` | One table, shared comments/status/assignee, less code |
| Agents are users | No special concept needed, assignable and auditable |
| Markdown as storage format | Agents read and write it natively, no conversion |
| Free status transitions | Simple and robust for agents, rules can be added later |
| One assignee | Keeps ownership clear and the model simple |
| Spring Boot 4 instead of 3 | 3.5 left OSS support in mid-2026 |
| Outbound GitHub polling | Local installations catch up after downtime without a public endpoint or relay |
| Polling instead of websockets | Enough for the use case, far less complexity |
| Session for humans, bearer token for agents | Standard, simple, no JWT handling |
| MCP as isolated adapter | Replaceable and extendable without touching the core |
| Official MCP Java SDK, stateless servlet transport | Smallest footprint (core SDK, Jackson 3, Reactor) compared to the Spring AI starter; a plain servlet behind the same security filter chain; stateless fits bearer tokens, every request carries its own actor |
