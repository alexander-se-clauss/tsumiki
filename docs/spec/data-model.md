# Data model

PostgreSQL schema for Flyway migration `V1__init.sql`. Entity and column names must match this file.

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
