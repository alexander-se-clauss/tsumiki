# Data model

PostgreSQL base schema for Flyway migration `V1__init.sql`. Entity and column names must match this file.

```sql
create table app_user (
  id            bigint generated always as identity primary key,
  login         varchar(100) not null,
  name          varchar(100) not null,
  type          varchar(10)  not null check (type in ('HUMAN', 'AGENT')),
  admin         boolean      not null default false,
  password_hash varchar(100),
  active        boolean      not null default true,
  created_at    timestamptz  not null default now(),
  constraint chk_human_has_password check (type = 'AGENT' or password_hash is not null),
  constraint chk_agent_not_admin    check (type = 'HUMAN' or admin = false)
);
create unique index uq_app_user_login on app_user (lower(login));

create table api_token (
  id           bigint generated always as identity primary key,
  user_id      bigint       not null references app_user (id) on delete cascade,
  name         varchar(100) not null,
  token_prefix varchar(12)  not null,          -- first characters, for display only
  token_hash   char(64)     not null unique,   -- sha-256 hex of the full token
  created_at   timestamptz  not null default now(),
  last_used_at timestamptz,
  revoked_at   timestamptz
);

create table project (
  id             bigint generated always as identity primary key,
  key            varchar(10)  not null unique check (key ~ '^[A-Z][A-Z0-9]{1,9}$'),
  name           varchar(100) not null,
  description    text         not null default '',
  ticket_counter integer      not null default 0,
  created_at     timestamptz  not null default now()
);

create table project_member (
  project_id bigint not null references project (id) on delete cascade,
  user_id    bigint not null references app_user (id) on delete cascade,
  primary key (project_id, user_id)
);

create table sprint (
  id         bigint generated always as identity primary key,
  project_id bigint       not null references project (id) on delete cascade,
  name       varchar(100) not null,
  goal       text         not null default '',
  start_date date,
  end_date   date,
  state      varchar(10)  not null default 'PLANNED' check (state in ('PLANNED', 'ACTIVE', 'CLOSED')),
  created_at timestamptz  not null default now(),
  check (start_date is null or end_date is null or end_date >= start_date)
);
create unique index uq_sprint_one_active on sprint (project_id) where state = 'ACTIVE';

create table ticket (
  id          bigint generated always as identity primary key,
  project_id  bigint           not null references project (id) on delete cascade,
  number      integer          not null,
  type        varchar(10)      not null check (type in ('EPIC', 'TASK', 'BUG')),
  title       varchar(200)     not null,
  description text             not null default '',
  status      varchar(15)      not null default 'BACKLOG'
              check (status in ('BACKLOG', 'DRAFT', 'ANALYSIS', 'IN_PROGRESS', 'REVIEW', 'DONE')),
  priority    varchar(10)      not null default 'MEDIUM'
              check (priority in ('LOW', 'MEDIUM', 'HIGH', 'URGENT')),
  assignee_id bigint           references app_user (id),
  reporter_id bigint           not null references app_user (id),
  epic_id     bigint           references ticket (id) on delete set null,
  sprint_id   bigint           references sprint (id) on delete set null,
  sort_order  double precision not null,
  version     bigint           not null default 0,
  created_at  timestamptz      not null default now(),
  updated_at  timestamptz      not null default now(),
  unique (project_id, number),
  check (type <> 'EPIC' or (epic_id is null and sprint_id is null))
);
create index ix_ticket_project_status on ticket (project_id, status);
create index ix_ticket_sprint         on ticket (sprint_id, sort_order);
create index ix_ticket_epic           on ticket (epic_id);
create index ix_ticket_assignee       on ticket (assignee_id);

create table comment (
  id         bigint generated always as identity primary key,
  ticket_id  bigint      not null references ticket (id) on delete cascade,
  author_id  bigint      not null references app_user (id),
  kind       varchar(10) not null default 'USER' check (kind in ('USER', 'SYSTEM')),
  body       text        not null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index ix_comment_ticket on comment (ticket_id, created_at);
```

## GitHub additions

Use new Flyway migrations in dependency order. DEMO-43 adds the author flag,
PR snapshots and links. DEMO-53 adds the connection table. DEMO-47
adds `checks_due`. IDs from GitHub are scoped by project so two connections
never share mutable snapshots.

```sql
alter table app_user add column github_author boolean not null default false;
alter table app_user add constraint chk_github_author check
  (not github_author or (type = 'AGENT' and not active and not admin and password_hash is null));
create unique index uq_github_author on app_user (github_author) where github_author;

create table pull_request (
  id bigint generated always as identity primary key,
  project_id bigint not null references project(id) on delete cascade,
  repository_id bigint not null,
  repository text not null,
  number bigint not null check (number > 0),
  title text not null,
  state text not null check (state in ('OPEN','CLOSED','MERGED')),
  draft boolean not null,
  head_ref text not null,
  base_ref text not null,
  head_sha text not null,
  checks text not null check (checks in ('NONE','PENDING','SUCCESS','FAILURE')),
  checks_due boolean not null default true,
  disconnected boolean not null default false,
  updated_at timestamptz not null,
  merged_at timestamptz,
  unique (project_id, repository_id, number)
);

create table ticket_pull_request (
  ticket_id bigint not null references ticket(id) on delete cascade,
  pull_request_id bigint not null references pull_request(id) on delete cascade,
  primary key (ticket_id, pull_request_id)
);
create index ix_link_pr on ticket_pull_request (pull_request_id);

create table github_connection (
  id bigint generated always as identity primary key,
  project_id bigint not null references project(id) on delete cascade,
  repository_id bigint not null,
  repository text not null,
  token_ciphertext bytea,
  nonce bytea,
  generation bigint not null default 1,
  baseline_at timestamptz,
  cursor_at timestamptz,
  last_success_at timestamptz,
  next_attempt_at timestamptz,
  failures integer not null default 0,
  error_code text,
  unique (project_id, repository_id),
  check ((token_ciphertext is null and nonce is null) or
         (token_ciphertext is not null and nonce is not null and octet_length(nonce) = 12))
);
create unique index uq_project_repository on github_connection (project_id, lower(repository))
  where token_ciphertext is not null;
```

- The singleton author has display name GitHub and a generated unused login.
  Identify it by flag, never by login. Hide it from user lists and reject user
  edits, token issuance, membership and assignment. Keep author references readable.
- Repository ID is GitHub's numeric ID. Store canonical full name and derive
  the HTTPS PR URL. PR timestamps come from GitHub. Links require equal project
  IDs. Add links once and retain them through renames and disconnection.
- `checks_due` marks heads whose check runs must still be read after closing; open
  PRs are always read. Set it on insert, a new SHA, a state change, disconnect and
  import. Reading the checks clears it unless they are pending.
- A null ciphertext means disconnected. Erase both secret fields and cancel
  scheduling on disconnect. Increment generation on disconnect, reconnect and
  rotation. Reconnect reuses the row and clears baseline and cursor. Rotation
  preserves both. A null baseline requires a full import. See [sync rules](api.md#github-synchronization).
- Repository names are unique only among connected rows: a disconnected row keeps
  its name and does not block another repository ID with the same name.

## Rules not expressible in SQL (enforced in services)

- `ticket.epic_id` must reference an `EPIC` ticket of the **same project**; a ticket of type `EPIC` cannot have an epic.
- `ticket.sprint_id` must reference a sprint of the **same project**; epics never have a sprint; tickets cannot be put into a `CLOSED` sprint.
- `ticket.assignee_id` must be an **active member** of the ticket's project.
- `ticket.type` is immutable after creation.
- `ticket.number` is assigned from `project.ticket_counter` and never reused.
- Backlog = tickets of a project with `sprint_id is null`. A **context** (for ordering) is a sprint or the backlog of a project.
- New tickets get `sort_order = max(sort_order in context) + 1000`, or `1000` in an empty context.
- Deleting an epic keeps its tickets (`epic_id` becomes null). Deleting a sprint is only allowed in state `PLANNED`; its tickets return to the backlog.
- Users are never deleted, only deactivated (`active = false`). Deactivated users cannot log in, their tokens stop working, they stay visible as authors and assignees.
- Comments of kind `SYSTEM` are created by the services only and cannot be edited or deleted through the API.
