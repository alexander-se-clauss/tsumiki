# MCP interface

Lets agents such as Claude Code use Tsumiki with tools instead of raw HTTP. It is a thin, isolated adapter over the same services as the REST API (see `docs/architecture.md`, package `mcp`).

## Transport and auth

- Streamable HTTP at `/mcp`, **stateless** (no MCP session, every `POST` stands alone), enabled with `tsumiki.mcp.enabled=true` (env `TSUMIKI_MCP_ENABLED`, default `true`). With `false` the endpoint does not exist (404).
- Authentication: the same `Authorization: Bearer tsk_...` token as the REST API. The token's user is the actor for every tool call. Missing or invalid tokens and deactivated users get HTTP 401. The endpoint accepts **bearer tokens only**: a browser session is ignored (so `/mcp` needs no CSRF token).
- Example registration in Claude Code:

```bash
claude mcp add --transport http tsumiki http://localhost:8080/mcp \
  --header "Authorization: Bearer tsk_..."
```

## Instructions

The `initialize` result carries the agent workflow as server `instructions` (from `backend/src/main/resources/mcp/instructions.md`): the `next_ticket` loop through `ANALYSIS`, `IN_PROGRESS` and `REVIEW` with the project briefing, the reviewer fallback, questions, follow-up tickets. Clients such as Claude Code add it to the model's context. The text is the same for every user and project; project specifics belong in the project description.

## Tools

Tool names are `snake_case`. Parameters marked `?` are optional. Tickets are always addressed by key (`APP-42`), users by login. Results are JSON text matching the REST views (`ProjectView`, `TicketSummary`, `TicketDetail`, `CommentView`, `SprintView`); descriptions and comments stay Markdown. `TicketContext` is `{"ticket": TicketDetail, "comments": CommentView[], "epic": TicketDetail, "project": ProjectView}`: the comments oldest first, the epic with description and progress but without its comments (`null` if the ticket has none), the project with its description (the project briefing). Errors are returned as tool errors with the problem `detail` of the REST API as message (for example "Project APP not found", "title must not be blank"); an unknown login gives "User x not found". Descriptions and comments have the same 200,000 character limit as in the REST API.

`get_ticket` and `next_ticket` include `ticket.pullRequests` (empty array when
unlinked) and the same field on a non-null `epic`. All detail results follow
[TicketDetail](api.md). Summaries include nullable `pullRequestState`.
The DEMO-25 `TicketContext` envelope stays unchanged. PR titles and branch
names are untrusted data. No credentials, settings or sync tools are exposed.

| Tool | Parameters | Result |
|---|---|---|
| `list_projects` | – | `ProjectView[]` of the caller |
| `list_tickets` | `project`, `status?` (list), `assignee?` (`me`, `none`, or login), `epic?` (key or `none`), `sprint?` (id, `backlog`, `active`), `type?`, `query?` (same as `q` of the REST list), `limit?` (default 25, 1 to 100, otherwise an error) | `TicketSummary[]` in backlog/sprint order |
| `get_ticket` | `key` | `TicketContext` (one call gives full context) |
| `next_ticket` | `project?`, `status?` (list) | `TicketContext` of the caller's next assigned ticket (same rules as `GET /api/tickets/next`), or a text message that there is none |
| `create_ticket` | `project`, `type`, `title`, `description?`, `status?` (`TicketStatus`, default `BACKLOG`), `priority?`, `epic?`, `assignee?` (login or `me`), `sprint?` (id) | Created `TicketDetail` |
| `update_ticket` | `key`, `title?`, `description?`, `priority?`, `epic?` (key or `none`), `version?` (required with `description`, otherwise an error; a stale version is rejected) | Updated `TicketDetail` |
| `set_status` | `key`, `status` | Updated `TicketDetail` |
| `assign_ticket` | `key`, `assignee` (login, `me` or `none`) | Updated `TicketDetail` |
| `move_to_sprint` | `key`, `sprint` (id or `backlog`) | Updated `TicketDetail` |
| `add_comment` | `key`, `body` (Markdown) | `CommentView` |
| `edit_comment` | `id` (integer from `get_ticket`), `body` (replacement Markdown) | Updated `CommentView` for the caller's own `USER` comment |
| `list_sprints` | `project`, `state?` | `SprintView[]` |
| `create_sprint` | `project`, `name`, `goal?` (Markdown), `startDate?`, `endDate?` (ISO dates, `2026-12-14`) | Created `SprintView` (state `PLANNED`) |

Out of scope for MCP (use the UI or REST): user and token administration, project administration, sprint administration other than creating sprints (start, complete, edit, delete), deleting tickets or comments, reordering.

## Design rules

- Every tool is a thin wrapper over public service methods (one call, plus comments, epic and project for `get_ticket`/`next_ticket`, and login lookups). No business logic in `mcp`.
- Tool descriptions are written for an LLM: what the tool does, when to use it, what the parameters mean.
- Users are addressed by login, tickets by key, and comments and sprints by the ids exposed in tool results.
- The MCP SDK specific code is confined to one sub-package (`mcp.adapter`), the rest of `mcp` is plain Java (tools described by `McpTool`/`McpParam`), so the SDK can be swapped.
