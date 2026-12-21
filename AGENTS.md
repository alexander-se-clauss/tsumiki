# AGENTS.md

Tsumiki is a small, self-hosted Jira-like tracker (projects, epics, tasks, sprints) used by humans and AI agents.
Backend: Java 21, Spring Boot, PostgreSQL. Frontend: React, TypeScript, MUI, Redux Toolkit with RTK Query. Shipped as one jar.

## Read first

- `docs/product.md` – what we build, and what we deliberately do not
- `docs/architecture.md` – structure, module boundaries, security
- `docs/conventions.md` – code style, testing
- `docs/spec/` – data model, REST API, MCP tools (source of truth)
- `docs/agent-guide.md` – how agents work with Tsumiki tickets
- `docs/steps/` – history: the 14 steps that built the base (all done, not a work queue)

## How to work

Work on this repository is planned and tracked as tickets in **Tsumiki itself**: project `DEMO` of the locally running instance (http://localhost:8080), through the `tsumiki` MCP tools. Humans review in the app. If the `tsumiki` tools are not available (app not running, MCP not connected), stop and say so.

1. **Find your ticket.** Call `next_ticket` with project `DEMO`. It returns your most urgent open ticket with its full context: one already in `DRAFT`, `ANALYSIS` or `IN_PROGRESS`, or a `BACKLOG` ticket of the active sprint (planned and ready to be worked on); never epics or tickets in `REVIEW`. No ticket: stop and say so (humans plan and start sprints).
2. **Read it fully**: the result contains the description, all comments, the epic and the project description (the project briefing, it names the reviewer). Then read the docs the ticket links to.
3. **Analyse.** Set the status to `ANALYSIS`, comment your plan with `add_comment`. If something is unclear and a wrong guess would be expensive: ask in a comment, assign the ticket to `Alex` with `assign_ticket` and stop.
4. **Implement** exactly that ticket, nothing from other tickets. Set the status to `IN_PROGRESS`. Always work on a branch of its own: create it from an up-to-date `main` before changing anything, named after the ticket key and a short slug (`demo-42-login-form`); never work directly on `main`. Write the tests the ticket lists, focused and without bloat (see `docs/conventions.md`). Run the checks below until everything is green.
5. **Review your own diff**: standard framework mechanisms instead of custom code, no unused code or config, no redundant tests (see `docs/conventions.md`).
6. If the spec is wrong or ambiguous, fix the spec doc as part of the ticket and say so in the handoff comment, the commit message and the pull request. Do not deviate silently.
7. **Follow-up work** you find on the way becomes a new ticket (`create_ticket`, project `DEMO`, with Goal / Context / Tasks / Tests / Acceptance criteria / Out of scope, self-contained so an agent can pick it up from the description alone). Do not widen the scope.
8. **Commit, push, open a pull request.** When all checks are green, always do all three, without asking first:
   - Commit the changes on the ticket branch with an imperative message that starts with the ticket key (`DEMO-42 Add login form`). One commit per ticket is fine. Never commit to `main`.
   - Push the branch (`git push -u origin <branch>`).
   - Open a pull request against `main` with `gh pr create`. Title = the commit subject. Put no other ticket key into the title or the branch name: a merge completes every ticket named there that is in `REVIEW`. Body: the ticket key, what changed, the tests, and the checks you ran with their result.
9. **Hand off.** Add a comment to the ticket with the branch name, the pull request URL, what you changed and how it was tested (the checks and their result). Then set the status to `REVIEW` and assign the ticket to `Alex`. Never merge the pull request and never set `DONE`: Alex reviews and merges. Tsumiki then sets `DONE` itself, also for merges it missed while it was not running; if it does not (see `docs/agent-guide.md`), Alex sets it.

## Commands

```bash
docker compose up -d db                      # local PostgreSQL
./backend/mvnw -f backend verify             # backend build + tests (+ frontend build), needs Docker
./backend/mvnw -f backend verify -Dskip.frontend   # same, without the frontend build
./backend/mvnw -f backend spring-boot:run    # run the app on :8080 (needs the db)
docker compose up --build                    # app + db in containers
cd frontend && npm run dev                   # Vite dev server on :5173
cd frontend && npm run lint && npm run typecheck && npm test
cd frontend && npm run api:generate          # regenerate src/api/generated.ts from docs/spec/openapi.json
```

## Rules

- **English only**: code, comments, UI texts, docs, commit messages. No i18n, no message bundles.
- **Keep it simple.** This tool is deliberately small. If a feature is not in `docs/product.md`, do not build it.
- **Use the framework, don't reinvent it.** Prefer Spring Boot / Spring Security mechanisms over hand-written infrastructure.
- **No new dependencies** beyond those named in `docs/architecture.md` without asking.
- **Never expose JPA entities** through REST or MCP. Use the view and command records of the services.
- **Respect module boundaries**: `web` and `mcp` talk to the public services only. Nothing outside `mcp` may depend on `mcp`. ArchUnit tests enforce this, do not weaken them.
- **Database changes** only via new Flyway migrations. Never edit a migration that is already committed (V1 may only be changed in step 2).
- **Secrets** never go into the repo. Configuration via environment variables.
- **Tests are part of the ticket.** No ticket is done without them.

## Definition of done

- Backend: `./backend/mvnw -f backend verify` is green.
- Frontend: lint, typecheck and tests are green.
- Acceptance criteria of the ticket are met.
- Docs touched by the change are up to date.
- Changes committed on the ticket branch (`DEMO-42 ...`), pushed, and a pull request against `main` open.
- Ticket in `REVIEW` and assigned to `Alex`, with a handoff comment containing the pull request URL.
