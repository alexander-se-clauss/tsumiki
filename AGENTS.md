# AGENTS.md

Tsumiki is a small, self-hosted Jira-like tracker (projects, epics, tasks, sprints) used by humans and AI agents.
Backend: Java 21, Spring Boot, PostgreSQL. Frontend: React, TypeScript, MUI, Redux Toolkit with RTK Query. Shipped as one jar.

## Read first

- `docs/product.md` – what we build, and what we deliberately do not
- `docs/architecture.md` – structure, module boundaries, security
- `docs/conventions.md` – code style, testing
- `docs/spec/` – data model, REST API, MCP tools (source of truth)
- `docs/steps/README.md` – ordered implementation steps with status

## How to work

1. Open `docs/steps/README.md` and take the first unchecked step.
2. Read that step file and the docs it links to.
3. Implement exactly that step. Do not pull in work from later steps.
4. Write the tests listed in the step, focused and without bloat (see `docs/conventions.md`). Run the checks below until everything is green.
5. Review your own diff before handing it in: standard framework mechanisms instead of custom code, no unused code or config, no redundant tests (see `docs/conventions.md`).
6. Tick the step's checkbox in `docs/steps/README.md`. **Do not commit.** Leave the changes uncommitted, summarize them and propose a commit message. A human reviews the step and commits it, or asks you to.
7. If the spec is wrong or ambiguous, fix the spec doc as part of the step and say so in the summary and the proposed commit message. Do not deviate silently.
8. If something is unclear and a wrong guess would be expensive, ask before building.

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
- **Tests are part of the step.** No step is done without them.

## Definition of done

- Backend: `./backend/mvnw -f backend verify` is green.
- Frontend: lint, typecheck and tests are green.
- Acceptance criteria of the step are met.
- Docs touched by the change are up to date.
- Step checkbox ticked, changes left uncommitted for review, with a proposed imperative English commit message.
