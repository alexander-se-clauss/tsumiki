# Step 07 – MCP adapter and agent guide

## Goal

Agents (for example Claude Code) can use Tsumiki through MCP tools. The adapter is isolated, optional and replaceable. A short guide tells agents how to work with the tracker.

## Read

`docs/spec/mcp.md`, `docs/architecture.md` (Layering and boundaries), `AGENTS.md` (rules).

## Tasks

1. Decide between the official MCP Java SDK and the Spring AI MCP server starter. Prefer the one with the smaller footprint that supports **Streamable HTTP** inside the existing Spring MVC app. Note the decision in `docs/architecture.md`.
2. Package `mcp`:
   - `mcp.adapter`: all SDK-specific code (server configuration, tool registration, transport wiring). Nothing else may import the SDK.
   - `mcp` (plain Java): tool implementations that call the public services (`ProjectService`, `TicketService`, `CommentService`, `SprintService`, `UserService` for login lookups) using the `Actor` of the authenticated token user.
   - Map logins to user ids and keys to tickets inside the tools, so agents never need ids.
3. Implement exactly the tools from `docs/spec/mcp.md`. Write precise tool and parameter descriptions for an LLM. Errors become MCP tool errors carrying the problem `detail`.
4. Security: `/mcp/**` goes through the same filter chain as the REST API (bearer token required). `tsumiki.mcp.enabled=false` removes the endpoint and all MCP beans.
5. **Agent guide** `docs/agent-guide.md`: how to create an agent user and token (admin UI or REST), how to register the server in Claude Code (`claude mcp add ...`), and a ready-to-copy snippet for a consuming project's `AGENTS.md`/`CLAUDE.md` describing the working loop (take `next_ticket`, read it fully, comment findings, move status `ANALYSIS` → `IN_PROGRESS` → `REVIEW`, never set `DONE`, reference ticket keys in commit messages).
6. Link the guide from `README.md`.

## Tests

- Each tool happy path through the MCP endpoint with a real bearer token (agent user, project member).
- Authorization: no token → 401, non-member agent gets not-found errors, inactive agent rejected.
- `tsumiki.mcp.enabled=false`: endpoint absent, application context still starts.
- ArchUnit: nothing outside `..mcp..` depends on it; only `..mcp.adapter..` imports the SDK; `..mcp..` does not depend on repositories/entities.

## Acceptance criteria

- With Claude Code (or an MCP inspector) connected to a local instance one can list projects, read a ticket with its comments, create a ticket, set status, assign and comment.
- Disabling MCP leaves the REST API unaffected.

## Out of scope

User/token/project/sprint administration via MCP, deleting tickets, resources/prompts, UI.
