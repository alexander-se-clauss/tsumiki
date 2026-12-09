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

Under construction. The implementation is broken into steps in [docs/steps/](docs/steps/README.md).

## Documentation

| Doc | Content |
|---|---|
| [AGENTS.md](AGENTS.md) | Instructions for coding agents working on this repo |
| [docs/product.md](docs/product.md) | Concepts, workflow, screens, non-goals |
| [docs/architecture.md](docs/architecture.md) | Structure, module boundaries, security, build |
| [docs/conventions.md](docs/conventions.md) | Code style and testing rules |
| [docs/spec/](docs/spec/) | Data model, REST API, MCP tools |
| [docs/agent-guide.md](docs/agent-guide.md) | Connecting an AI agent (Claude Code) via MCP |
| [docs/steps/](docs/steps/README.md) | Ordered implementation steps |

## Quick start

```bash
docker compose up -d db
TSUMIKI_ADMIN_LOGIN=admin TSUMIKI_ADMIN_PASSWORD=change-me ./backend/mvnw -f backend spring-boot:run
# open http://localhost:8080
```

Or everything in containers: `docker compose up --build`.

For frontend development run `npm run dev` in `frontend/` (Vite on :5173, proxies `/api` and `/mcp` to :8080).
