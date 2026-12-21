# Agent guide

How to let an AI agent such as Claude Code or Codex work with Tsumiki through MCP. Agents are regular users of type `AGENT`. They authenticate with an API token and only see the projects they are a member of. The tools are listed in [spec/mcp.md](spec/mcp.md).

## 1. Create an agent user and token

You need to be an admin. In the admin UI, create a user of type Agent and a token for it, then add the agent as a member in the project settings. The token is shown only once.

The same with the REST API (`curl`, session login with the CSRF cookie):

```bash
BASE=http://localhost:8080
JAR=$(mktemp)
xsrf() { awk '$6 == "XSRF-TOKEN" { print $7 }' "$JAR"; }

curl -s -c "$JAR" "$BASE/api/auth/me" > /dev/null    # fetch the XSRF cookie
curl -s -b "$JAR" -c "$JAR" -H "X-XSRF-TOKEN: $(xsrf)" -H 'Content-Type: application/json' \
  -d '{"login":"admin","password":"change-me"}' "$BASE/api/auth/login"

# create the agent; note the "id" in the response
curl -s -b "$JAR" -c "$JAR" -H "X-XSRF-TOKEN: $(xsrf)" -H 'Content-Type: application/json' \
  -d '{"login":"claude","name":"Claude Code","type":"AGENT"}' "$BASE/api/users"

# create a token for it; "token" (tsk_...) is only returned here
curl -s -b "$JAR" -c "$JAR" -H "X-XSRF-TOKEN: $(xsrf)" -H 'Content-Type: application/json' \
  -d '{"name":"laptop"}' "$BASE/api/users/<id>/tokens"

# make it a member of the project (the admin can do that for every project)
curl -s -b "$JAR" -c "$JAR" -H "X-XSRF-TOKEN: $(xsrf)" -X PUT "$BASE/api/projects/APP/members/<id>"
```

## 2. Register the MCP server

The token dialog in the admin UI shows the same snippets with the address of your instance. Give each agent its own user and token: `next_ticket` and the ticket history go by user.

### Claude Code

```bash
claude mcp add --transport http tsumiki http://localhost:8080/mcp \
  --header "Authorization: Bearer tsk_..."
```

Check it with `claude mcp list`, or in a session with `/mcp`. Keep the token out of the repository: use `--scope user` or `--scope local` instead of the shared `.mcp.json`.

### Codex

Add the server to `~/.codex/config.toml` and restart Codex:

```toml
[mcp_servers.tsumiki]
url = "http://localhost:8080/mcp"
http_headers = { Authorization = "Bearer tsk_..." }
```

Check it with `codex mcp list`. The token is stored in plain text, so use the config in your home directory, not a `.codex/config.toml` in the repository. To keep it out of the file, replace `http_headers` with `bearer_token_env_var = "TSUMIKI_TOKEN"` and set that environment variable wherever Codex is started.

### Switching it off

The endpoint can be switched off on the server with `TSUMIKI_MCP_ENABLED=false`.

## 3. Tell the agent how to work

The workflow comes from the server: when a client connects to `/mcp`, Tsumiki sends it as MCP server instructions, and Claude Code adds them to the model's context. Nothing needs to be copied into the repository. The text is [backend/src/main/resources/mcp/instructions.md](../backend/src/main/resources/mcp/instructions.md); it names no project or user.

Per-project details belong in the project description, the project briefing: `next_ticket` and `get_ticket` return it together with the ticket, its comments and its epic, and the instructions tell the agent to follow it. Put there: conventions, checks, and the reviewer who gets tickets reported by agents. In the consuming repository's `AGENTS.md` or `CLAUDE.md`, add only what is specific to that repository:

```markdown
## Ticket tracker (Tsumiki)

Work is tracked in Tsumiki, project `APP`, through the `tsumiki` MCP tools.
Run these checks before handing a ticket off to REVIEW: `npm run lint && npm test`.
```

Agents hand tickets off in REVIEW and never set DONE. With GitHub sync enabled,
an authorized merge into the default branch can complete review automatically.
On the first poll that sees the merge, Tsumiki completes only tickets still in
REVIEW whose keys appear in the PR title or source branch. Initial and reconnect
imports establish a baseline without completing tickets. Moving a ticket back
to REVIEW does not replay a merge.
