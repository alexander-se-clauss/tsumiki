# Step 03 – Authentication, users and API tokens

## Goal

Real security: humans log in with a session, agents use bearer tokens, admins manage users and tokens. The first admin is bootstrapped from the environment.

## Read

`docs/architecture.md` (Authentication, Authorization model), `docs/spec/api.md` (Auth, Users and tokens), `docs/spec/data-model.md`.

## Tasks

1. **`UserService`** (public, package `user`) with `UserView` and command records: create user, update user, list users, find by login. Rules: unique login (case-insensitive, else `ConflictException`), `HUMAN` requires a password (min 8 chars, BCrypt), `AGENT` has none, only humans can be admin, deactivated users cannot be activated implicitly. Admin-only operations check `actor.admin()`.
2. **`ApiTokenService`** (package `auth`): create token for a user (random 32 bytes, URL-safe, prefix `tsk_`; store SHA-256 hex hash and a display prefix; return the secret once), list, revoke, authenticate (hash lookup, not revoked, user active, update `last_used_at` at most once per minute).
3. **Security configuration** (`auth`):
   - Public: `POST /api/auth/login`, `/actuator/health`, static resources, SPA routes, OpenAPI docs. Everything under `/api/**` and `/mcp/**` requires authentication.
   - `BearerTokenFilter` authenticates `Authorization: Bearer tsk_...`, stateless.
   - Session login for humans (`JSESSIONID`, HttpOnly, SameSite=Lax), logout, CSRF with cookie/header pattern per Spring Security's SPA recipe; bearer requests are exempt from CSRF.
   - Unauthenticated: JSON 401 problem details, never a redirect. Forbidden: JSON 403.
   - Controllers get the `Actor` with `@AuthenticationPrincipal Actor` (the principal of the security context).
4. **Controllers** in `web`: `AuthController` (`login`, `logout`, `me`, `password`), `UserController` (`GET/POST/PATCH /api/users`, tokens endpoints, `DELETE /api/tokens/{id}`) exactly as in `docs/spec/api.md`.
5. **Global exception handler** in `web`: maps the `common` exceptions and validation errors to RFC 7807 responses with the status codes from the spec.
6. **Bootstrap**: on startup, if no user exists and `TSUMIKI_ADMIN_LOGIN` and `TSUMIKI_ADMIN_PASSWORD` are set, create that human admin. If the table is empty and they are not set, log a clear warning.
7. Deactivated users: login fails with 401, their tokens are rejected.

## Tests

- Login success and failure, logout, `me` with session and with bearer token, inactive user rejected.
- CSRF: session-authenticated `POST` without token is 403, with token succeeds; bearer `POST` needs no CSRF token.
- Token lifecycle: secret only in the create response, stored hash differs from secret, revoked token rejected, token of deactivated user rejected.
- Admin-only enforcement (403 for non-admin on create user, tokens).
- Validation: short password, duplicate login (409), agent with password (400), agent as admin (400).
- Bootstrap creates the admin exactly once.
- ArchUnit stays green.

## Acceptance criteria

- With a bootstrapped admin one can log in via the API, create a human and an agent user, create a token for the agent and call `GET /api/auth/me` with it.
- No endpoint under `/api` is reachable without authentication except login.

## Out of scope

Projects, tickets, rate limiting of login attempts, password reset, SSO, UI.
