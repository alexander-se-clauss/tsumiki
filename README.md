# Tsumiki

A small, self-hosted Jira-like ticket tracker for humans and AI agents: projects, epics, tasks and sprints, nothing more.

*Tsumiki (積み木) means "building blocks": tasks stack into epics, epics into projects.*

## What it is

- Manage a development effort with **projects, epics, tasks/bugs and sprints**.
- Most of the work lives in **tickets**: status (backlog → draft → analysis → in progress → review → done), assignee, Markdown description, comments.
- Humans use the browser UI. AI agents such as Claude Code use the same REST API or the built-in MCP endpoint. Agents are regular users.
- One Spring Boot application (with the React UI bundled), one PostgreSQL database.

## What it is not

No dashboards, reports, burndown charts, story points, custom fields, workflow editor, notifications, mobile UI or i18n. See [docs/product.md](docs/product.md).

## Status

Version 0.1.0: all planned features are in. See [CHANGELOG.md](CHANGELOG.md).

## Documentation

| Doc | Content |
|---|---|
| [AGENTS.md](AGENTS.md) | Instructions for coding agents working on this repo |
| [docs/product.md](docs/product.md) | Concepts, workflow, screens, non-goals |
| [docs/architecture.md](docs/architecture.md) | Structure, module boundaries, security, build |
| [docs/conventions.md](docs/conventions.md) | Code style and testing rules |
| [docs/spec/](docs/spec/) | Data model, REST API, MCP tools |
| [docs/agent-guide.md](docs/agent-guide.md) | Connecting an AI agent (Claude Code, Codex) via MCP |
| [docs/steps/](docs/steps/README.md) | Ordered implementation steps |
| [docs/ideas.md](docs/ideas.md) | Ideas deliberately not built |

## Quick start

Needs Docker.

```bash
docker compose up --build
# open http://localhost:8080 and sign in as admin / change-me
```

Set your own admin password before the first start: `TSUMIKI_ADMIN_PASSWORD=... docker compose up --build`. The admin is only created while the user table is empty.

To connect an AI agent such as Claude Code or Codex, follow [docs/agent-guide.md](docs/agent-guide.md).

## Self-hosting

`compose.yaml` runs the app and PostgreSQL. The data lives in the named volume `db-data`. The app container is healthy when `/actuator/health` answers. Put a TLS-terminating reverse proxy in front of it and set `SERVER_SERVLET_SESSION_COOKIE_SECURE=true`.

| Variable | Default (compose) | Meaning |
|---|---|---|
| `TSUMIKI_ADMIN_LOGIN` | `admin` | First admin, created only when no user exists |
| `TSUMIKI_ADMIN_PASSWORD` | `change-me` | Password of the first admin (8 or more characters) |
| `POSTGRES_PASSWORD` | `tsumiki` | Database password; used only when the volume is created the first time |
| `TSUMIKI_PORT` | `8080` | Port the app is published on |
| `SERVER_SERVLET_SESSION_COOKIE_SECURE` | `false` | `true` behind HTTPS: session and XSRF cookies get the `Secure` flag |
| `TSUMIKI_MCP_ENABLED` | `true` | `false` switches the MCP endpoint off |
| `TSUMIKI_GITHUB_ENCRYPTION_KEY` | unset | Base64-encoded random 32-byte key (`openssl rand -base64 32`) that encrypts the GitHub tokens. Back it up separately from the database; without it GitHub connections are disabled |
| `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | the `db` service | Database connection when you run the jar or image without this compose file |

Backup and restore:

```bash
docker compose exec -T db pg_dump -U tsumiki -Fc tsumiki > tsumiki.dump
docker compose exec -T db pg_restore -U tsumiki -d tsumiki --clean < tsumiki.dump
```

## Development

```bash
docker compose up -d db
TSUMIKI_ADMIN_LOGIN=admin TSUMIKI_ADMIN_PASSWORD=change-me ./backend/mvnw -f backend spring-boot:run
# open http://localhost:8080
```

- Demo data: add `SPRING_PROFILES_ACTIVE=dev` to the run command. It creates a project `DEMO`, an agent `claude-code`, epics, tickets in all statuses and two sprints, once.
- Frontend: `npm run dev` in `frontend/` (Vite on :5173, proxies `/api` and `/mcp` to :8080).
- Checks: `./backend/mvnw -f backend verify` (needs Docker), and in `frontend/` `npm run lint && npm run typecheck && npm test`.
- End-to-end smoke test against a running instance: `cd frontend && npx playwright install chromium` once, then `npm run e2e`. `E2E_BASE_URL` (default `http://localhost:8080`) and `TSUMIKI_ADMIN_LOGIN` / `TSUMIKI_ADMIN_PASSWORD` select the instance. It creates a project and an agent user, so do not point it at production data.
