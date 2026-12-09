# Agent guide

How to let an AI agent such as Claude Code work with Tsumiki through MCP. Agents are regular users of type `AGENT`. They authenticate with an API token and only see the projects they are a member of. The tools are listed in [spec/mcp.md](spec/mcp.md).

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

## 2. Register the MCP server in Claude Code

```bash
claude mcp add --transport http tsumiki http://localhost:8080/mcp \
  --header "Authorization: Bearer tsk_..."
```

Check it with `claude mcp list`, or in a session with `/mcp`. Keep the token out of the repository: use `--scope user` or `--scope local` instead of the shared `.mcp.json`. The endpoint can be switched off on the server with `TSUMIKI_MCP_ENABLED=false`.

## 3. Tell the agent how to work

Copy this into the consuming project's `AGENTS.md` or `CLAUDE.md` and replace `APP` with the project key:

```markdown
## Ticket tracker (Tsumiki)

Work is tracked in Tsumiki, project `APP`, through the `tsumiki` MCP tools.

1. Take the next ticket with `next_ticket` (project `APP`). If there is none, stop and say so.
2. Read the whole ticket: description and all comments. `next_ticket` and `get_ticket` return both.
   If it belongs to an epic, read the epic too.
3. Set the status to `ANALYSIS` while you analyse. Record findings, open questions and your plan
   with `add_comment` (Markdown). If something is unclear, ask in a comment, assign the ticket back
   to the reporter with `assign_ticket` and stop.
4. Set the status to `IN_PROGRESS` when you start implementing.
5. When you are done, comment what you changed and how it was tested, then set the status to `REVIEW`
   and assign the ticket to the reporter. If the reporter is yourself or another agent, assign it to
   the reviewer named in the project description (`list_projects`).
6. Never set a ticket to `DONE`. Humans do that after review.
7. Reference the ticket key in every commit message, e.g. `APP-42 Add login form`.
8. Create new tickets with `create_ticket` for follow-up work you find, instead of widening the scope.
   Structure the description as Goal / Context / Tasks / Tests / Acceptance criteria / Out of scope.
```
