# Step 01 – Project skeleton

## Goal

A buildable, runnable, empty application: Spring Boot backend, React frontend bundled into one jar, PostgreSQL via Docker Compose, CI-ready build.

## Read

`docs/architecture.md` (tech stack, repository layout, build), `docs/conventions.md`.

## Tasks

1. **Backend** in `backend/`: Maven project with wrapper, Java 21, latest stable Spring Boot 4.x, group `dev.tsumiki`, artifact `tsumiki`, main class `dev.tsumiki.TsumikiApplication`. Dependencies: web, data-jpa, security, validation, flyway (+ postgresql driver), actuator, springdoc-openapi. Test dependencies: the matching Boot 4 test starters (webmvc, data-jpa, security), Testcontainers (junit-jupiter, postgresql), ArchUnit.
2. Create the empty feature packages from `docs/architecture.md` (`common`, `user`, `auth`, `project`, `ticket`, `sprint`, `web`, `mcp`) with a `package-info.java` each.
3. `application.yml`: datasource from env (`SPRING_DATASOURCE_*`) with local defaults matching `compose.yaml`, `spring.jpa.open-in-view=false`, `spring.jpa.hibernate.ddl-auto=validate`, Flyway enabled, actuator exposing only `health`, `tsumiki.mcp.enabled` defaulting to `true`.
4. Temporary security config that permits everything (replaced in step 3), so the app and health endpoint are reachable.
5. **Frontend** in `frontend/`: Vite + React + TypeScript (strict), MUI + `@mui/icons-material`, Redux Toolkit, React Router, Vitest + Testing Library, ESLint, Prettier. Scripts: `dev`, `build`, `lint`, `typecheck`, `test`. Vite dev server proxies `/api`, `/mcp`, `/v3` and `/actuator` to `http://localhost:8080`. The app shows a minimal MUI page ("Tsumiki") using the store and router, plus one passing test.
6. **Single jar**: configure `frontend-maven-plugin` (working directory `../frontend`, installs Node, runs `npm ci` and `npm run build`) and copy `frontend/dist` into `target/classes/static`. Skip the frontend build with a Maven property (for example `-Dskip.frontend`) for fast backend iterations.
7. **SPA forwarding**: requests that do not start with `/api`, `/mcp`, `/v3`, `/actuator` and do not match a static file return `index.html`.
8. `compose.yaml`: service `db` (postgres, volume, healthcheck, port 5432, user/password/db `tsumiki`) and service `app` (built from `Dockerfile`, depends on `db`, env for datasource and admin, port 8080). `Dockerfile`: multi-stage (Maven + Node build, slim JRE run).
9. `.gitignore`, `.editorconfig`, `.gitattributes` (LF line endings).
10. ArchUnit test class with the four rules from `docs/architecture.md`. They pass trivially now and guard everything that follows.
11. Update the **Commands** section in `AGENTS.md` and the Quick start in `README.md` if anything differs from reality.

## Tests

- Context-loads test using Testcontainers PostgreSQL.
- ArchUnit rules.
- One frontend test (page renders).

## Acceptance criteria

- `./backend/mvnw -f backend verify` is green and produces one executable jar containing the SPA.
- `docker compose up -d db` then running the jar serves the UI at `http://localhost:8080/` and `GET /actuator/health` returns `UP`.
- `cd frontend && npm run lint && npm run typecheck && npm test` is green.
- `docker compose up --build` starts app and db end to end.

## Out of scope

Any schema, domain code, real security, real UI.
