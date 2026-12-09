# Step 02 – Database schema and persistence

## Goal

The complete database schema exists as a Flyway migration, with JPA entities and repositories for all tables and a reusable integration test setup.

## Read

`docs/spec/data-model.md`, `docs/architecture.md` (backend structure and boundaries), `docs/conventions.md` (backend).

## Tasks

1. `V1__init.sql` with the SQL from `docs/spec/data-model.md` (this is the only time V1 may be edited later, if the spec changes before the first release).
2. JPA entities, **package-private** in their feature package, with explicit table and column names:
   - `user`: `UserEntity` (`app_user`)
   - `auth`: `ApiTokenEntity` (moved here from `user` in step 3, so that `ApiTokenService` in `auth` can own it)
   - `project`: `ProjectEntity`, `ProjectMemberEntity` (composite key)
   - `sprint`: `SprintEntity`
   - `ticket`: `TicketEntity` (with `@Version` on `version`), `CommentEntity`
   Enums as Java enums stored as strings (`@Enumerated(EnumType.STRING)`).
3. Spring Data repositories, package-private, with only the queries needed later in obvious cases (for example `findByKey`, `findByLoginIgnoreCase`). Do not add speculative queries.
4. `common`: `Actor` record (`userId`, `login`, `type`, `admin`), exception classes (`NotFoundException`, `ConflictException`, `ForbiddenException`, `ValidationException`), a `Clock` bean.
5. Test support: a shared PostgreSQL Testcontainer (singleton, reused), a base class or extension for `@SpringBootTest`/`@DataJpaTest` integration tests, and small test data builders.
6. Make sure `spring.jpa.hibernate.ddl-auto=validate` passes against the migration (entity mapping equals schema).

## Tests

- Migration applies on an empty database; Hibernate validation passes.
- Constraint tests (via repositories): duplicate login (case-insensitive) rejected, duplicate project key rejected, invalid project key rejected, `(project_id, number)` unique, epic cannot have `epic_id` or `sprint_id`, only one `ACTIVE` sprint per project, agent cannot be admin, human needs a password hash.
- Optimistic locking: concurrent update of a ticket fails on the stale version.
- Cascade: deleting a project removes tickets, sprints, comments, members; deleting an epic nulls `epic_id` of its tickets.

## Acceptance criteria

- `verify` is green, all constraint tests pass.
- Entities and repositories are not visible outside their package (ArchUnit rule 4 is meaningful now).

## Out of scope

Services, REST, security, any business rules beyond what the schema enforces.
