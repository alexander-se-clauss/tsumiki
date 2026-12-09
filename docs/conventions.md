# Conventions

## General

- English everywhere: code, comments, UI texts, docs, commit messages.
- Small focused commits with imperative messages ("Add ticket move endpoint").
- No dead code, no commented-out code, no TODO without a short explanation.
- Prefer boring and obvious over clever. When in doubt, do less.
- **Don't reinvent the wheel.** Before writing infrastructure code, use what Spring Boot, Spring Security and the other libraries in `docs/architecture.md` already offer (configurers, filters, handlers, `@AuthenticationPrincipal`, `ProblemDetail`, ...). Write custom code only when the framework has nothing for it, and say why in a short comment.
- **Review your own code before handing it in.** Read every changed file in full. Remove unused parameters, methods, classes, imports, constants and config entries (including properties that only repeat framework defaults). Keep visibility as narrow as possible.

## Backend

- Java 21. Use records for views, commands and request DTOs.
- Lombok to cut boilerplate in classes: `@RequiredArgsConstructor` for injection, `@Getter`/`@Setter` and `@NoArgsConstructor(access = PROTECTED)` on entities, `@Slf4j` for logging. No `@Data`, `@EqualsAndHashCode` or `@ToString` on entities (lazy loading, identity). No `@SneakyThrows`, no `val`/`var`.
- Mark fields of views and commands that can be `null` with JSpecify `@Nullable`; the OpenAPI document shows them as nullable.
- Constructor injection only. No field injection.
- Package-private by default; only services, views and commands are public.
- Transactions on service methods (`@Transactional`, `readOnly = true` for queries).
- Entities: JPA with explicit `@Table`/`@Column` names matching the schema. Keep them dumb, logic belongs into services.
- Validation with Jakarta Bean Validation on request DTOs and commands. Business rule violations throw the exceptions from `common` (`NotFoundException`, `ConflictException`, `ForbiddenException`, `ValidationException`), mapped to problem details in one `@RestControllerAdvice`.
- Time: inject a `Clock`, never call `Instant.now()` directly in services.
- SQL only through JPA/JPQL, native SQL only where needed (ticket counter, renumbering) and commented why.
- Logging with SLF4J. Never log passwords or tokens.
- Migrations: `V<n>__<description>.sql`, one logical change each, never edited after commit.

## Backend tests

- Integration tests run against a real PostgreSQL via Testcontainers (one container per JVM, shared by all test contexts). No H2.
- Annotate with `@IntegrationTest` (full context) or `@PersistenceTest` (JPA slice, rolled back per test). Create rows owned by other features with `TestData` (plain SQL), since their entities are package-private.
- Service tests cover business rules and authorization (member vs non-member vs admin).
- Controller tests (`MockMvc` or `WebTestClient`) cover status codes, validation errors, auth (session, bearer, CSRF) and JSON shape.
- ArchUnit tests guard the module boundaries (see `docs/architecture.md`).
- Test names describe behaviour: `movesTicketIntoSprintAndAppendsSystemComment`.
- **Focused tests, no bloat.** Write the tests the step lists, roughly one test per behaviour, and nothing more. Do not test the same rule on several layers (for example a service test plus an API test). Do not test framework behaviour, and do not write one test per endpoint for a cross-cutting rule. Related assertions about one behaviour belong in a single test.

## Frontend

- TypeScript strict. No `any`, no non-null assertions without a reason.
- Function components and hooks only.
- Server data only via RTK Query. Redux slices only for UI state.
- Use MUI components and the `sx` prop. No additional CSS framework, no global CSS beyond a minimal reset.
- Feature folders (`features/<name>/`) own their components, slices and tests. Shared building blocks live in `components/`.
- Every list has an empty state, every request a loading and an error state (MUI `Skeleton`, `Alert`).
- Forms: controlled MUI inputs, simple validation, server errors shown inline. No form library unless it clearly pays off.
- Accessibility basics: labels on inputs, `aria-label` on icon buttons, keyboard-usable dialogs.
- Visual style: clean and calm, text first, icons only where they help (status, priority, actions). Light theme: ink on near-white, warm greys, hairline borders, one vermilion accent used sparingly (primary action, current page, active sprint). Navigation lives in the left sidebar; each page has one `PageHeader` toolbar and never repeats the project name. See `docs/steps/14-ui-redesign.md`.

## Frontend tests

- Vitest and Testing Library. Test behaviour, not implementation: render a feature, interact, assert on visible output.
- Mock the network at the fetch level (MSW) rather than mocking RTK Query internals.
- Keep tests few and meaningful: critical flows (login, create ticket, edit ticket, move on board).

## Documentation

- `docs/spec/` is the source of truth for data model, API and MCP tools. Change the spec first (or in the same commit) when behaviour changes.
- Keep docs short. Prefer tables and examples over prose.
