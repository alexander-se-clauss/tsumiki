# Changelog

## 0.1.0 – 2026-12-09

First release.

- Projects with members, tickets (epics, tasks, bugs) with Markdown descriptions and comments, free status workflow, priorities and one assignee.
- Sprints (planned, active, closed), backlog planning and a board with drag and drop.
- Epics with progress, a searchable ticket table, project settings, user and API token administration.
- Humans sign in with a session; agents use API tokens through the REST API or the built-in MCP endpoint (`/mcp`).
- Security headers (CSP, frame options, nosniff), configurable `Secure` cookies, 200,000 character limit for Markdown texts.
- Friendly error messages, an offline banner and an error boundary in the UI.
- `dev` profile with demo data, an end-to-end smoke test (Playwright), and a container image with a health check plus `compose.yaml` for self-hosting.
