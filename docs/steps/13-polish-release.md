# Step 13 – Polish and release

## Goal

Make it pleasant, robust and easy to run: consistent UI states, seed data for development, an end-to-end smoke test and a production-ready container.

## Read

`docs/architecture.md` (Build and deployment), `docs/conventions.md`.

## Tasks

1. **UI review pass**: consistent spacing and typography, loading skeletons, empty states and error alerts everywhere, sensible page titles (`document.title`), keyboard handling in dialogs (Enter submits, Esc closes), focus management, favicon. Fix visual rough edges; do not add features.
2. **Error handling**: unexpected errors show a friendly message with the problem `detail`; network loss shows a non-blocking banner; an error boundary protects the app shell.
3. **Seed data** for development: a `dev` Spring profile that creates a demo project, an agent user "claude-code", a few epics, tasks and bugs in all statuses, one active and one planned sprint. Never active in production.
4. **End-to-end smoke test** (Playwright or an equivalent minimal setup, runnable with one command against a started instance): login, create project, create ticket, drag a card on the board, add a comment, create an agent token and call `GET /api/auth/me` with it.
5. **Hardening**: security headers (CSP suitable for the bundled SPA, `X-Content-Type-Options`, frame options), cookie flags configurable for HTTPS (`Secure` via property), request size limits for descriptions and comments (for example 200 KB), sensible logging (no secrets), graceful shutdown.
6. **Container**: slim runtime image, non-root user, health check on `/actuator/health`, `compose.yaml` ready for self-hosting with a named volume for PostgreSQL. Document required environment variables and a backup hint (`pg_dump`).
7. **Docs**: README quick start verified from scratch, `docs/agent-guide.md` verified against a real Claude Code setup, screenshots optional. Tag the first version `v0.1.0` and write a short `CHANGELOG.md`.

## Tests

- E2E smoke test green.
- A test that the `dev` seed profile is not active by default.
- `verify`, frontend checks and the container build are green.

## Acceptance criteria

- `docker compose up --build` on a clean machine yields a working instance; the quick start in the README works verbatim.
- All steps 1 to 13 are ticked in `docs/steps/README.md`.

## Out of scope

New features. Ideas that come up go into a `docs/ideas.md` list, not into the code.
