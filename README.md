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
| `TSUMIKI_GITHUB_ENCRYPTION_KEY` | unset | Base64-encoded random 32-byte key that encrypts the GitHub tokens; without it GitHub connections are disabled. See [GitHub integration](#github-integration) |
| `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | the `db` service | Database connection when you run the jar or image without this compose file |

Backup and restore:

```bash
docker compose exec -T db pg_dump -U tsumiki -Fc tsumiki > tsumiki.dump
docker compose exec -T db pg_restore -U tsumiki -d tsumiki --clean < tsumiki.dump
```

## GitHub integration

Optional. Tsumiki polls GitHub.com repositories, shows their pull requests and CI state on tickets, and completes reviewed tickets when a human merges. It only reads from GitHub and only makes outbound HTTPS requests to `api.github.com`: a local installation needs no public URL, webhook, tunnel or relay.

### 1. Set the encryption key

Tsumiki stores GitHub tokens encrypted with a key that you provide. Generate it once:

```bash
openssl rand -base64 32
```

With compose, put it into a `.env` file next to `compose.yaml` (git ignores it) and run `docker compose up -d`:

```bash
TSUMIKI_GITHUB_ENCRYPTION_KEY=<the generated key>
```

Without compose, set the same environment variable for the process and restart it. Keep a copy of the key in a password manager, not next to the database backups: a database dump contains the encrypted tokens and is only safe without the key.

### 2. Create a token for each repository

On GitHub, create a [fine-grained personal access token](https://github.com/settings/personal-access-tokens/new):

- **Resource owner**: the owner of the repository. An organization may have to approve the token first.
- **Repository access**: *Only select repositories*, and select just this one.
- **Repository permissions**: *Pull requests: Read-only*. GitHub adds *Metadata: Read-only* itself. Nothing else, and no write access.
- **Expiration**: note the date, and [replace the token](#replace-disconnect-reconnect) before it.

CI state comes from GitHub check runs, for which fine-grained tokens have no permission of their own. Reading them is not yet verified for private repositories, and the connection test does not check it. If GitHub refuses it, pull requests are still imported, but polling then pauses with the error *The token cannot read this repository or its pull requests*.

### 3. Connect the repository

As an admin, open the project, then *Settings* → *GitHub repositories* → *Connect repository*. Enter `owner/name` (not the URL) and the token. *Test* checks the access without saving anything; *Connect* checks again, saves, and starts the import. The state goes from *Importing* to *Connected*. A project can have several repositories. Only admins see this section; members see the linked pull requests.

### What happens then

- **Polling**: about once a minute. *Sync now* does it at once.
- **Links**: a ticket key of the project in the pull request title or source branch (`demo-42-login-form`) links the pull request to the ticket. Links stay, also when the key is removed later.
- **Completion**: when Tsumiki first sees that a pull request was merged into the default branch, it sets the tickets whose keys are in the title or source branch at that moment to DONE, but only those in REVIEW. The ticket history shows this as the author *GitHub*. Who may merge is up to GitHub.
- **Import**: the first import after connecting or reconnecting links all existing pull requests and never completes tickets.
- **Downtime**: merges that happen while Tsumiki is off are picked up after the next start.
- **By hand**: each merge counts once. If the ticket was not in REVIEW at that time, or the merge happened before the import finished, set DONE yourself.

### Replace, disconnect, reconnect

- **Replace token**: tests the new token first; if that fails, the old one stays in use. Links and sync progress are kept. Revoke the old token on GitHub afterwards.
- **Disconnect**: stops polling and erases the token from Tsumiki. Linked pull requests stay on the tickets, marked as disconnected. Revoke the token on GitHub as well.
- **Reconnect**: needs a token again and repeats the import, so merges from the disconnected time do not complete tickets.

### Errors and recovery

The settings show the last success, the next attempt and the error. Existing links stay visible during an error.

| Message | What to do |
|---|---|
| GitHub rejected the token | It expired or was revoked. *Replace token* |
| The token cannot read this repository or its pull requests | Check the token's repository and permissions, then *Sync now*, or *Replace token*. If the repository was renamed or moved: *Disconnect*, then *Connect repository* with the new name; the links are kept |
| The stored token cannot be decrypted with the server key | The key has changed. Restore the old key, restart and *Sync now*, or *Replace token* to store a token under the current key |
| The repository on GitHub is no longer the connected one | Another repository now has this name, for example because it was deleted and recreated. *Disconnect*, then *Connect repository* with the same name. The new repository is imported; pull requests of the old one stay on the tickets, marked as disconnected |
| GitHub rate limit reached | Wait. Tsumiki continues after GitHub's deadline; *Sync now* does not skip it |
| GitHub was not reachable, GitHub answered with an error | Nothing. Tsumiki retries after 1, 2, 4, 8, then every 15 minutes; *Sync now* retries at once |

The first four pause the connection until you act.

- **Rate limits**: GitHub counts requests per user, across all of that user's tokens (usually 5,000 per hour). An idle repository needs 2 requests per poll, plus one for each linked open pull request: with 10 of them about 720 per hour.
- **Warning "The server has no GitHub encryption key"**: the variable is missing or not a Base64-encoded 32-byte key; the server log says which. Polling stops, tickets and links keep working. Set the key and restart.
- **Lost key**: the stored tokens cannot be recovered. Generate a new key, restart, and use *Replace token* on every connected repository. The same steps change the key on purpose. Nothing else is encrypted with it.
- **Restored database**: use the key that was set when the dump was made.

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
