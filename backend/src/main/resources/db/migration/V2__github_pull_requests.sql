-- Protected GitHub author, pull request snapshots and their ticket links (docs/spec/data-model.md)

alter table app_user add column github_author boolean not null default false;
alter table app_user add constraint chk_github_author check
  (not github_author or (type = 'AGENT' and not active and not admin and password_hash is null));
create unique index uq_github_author on app_user (github_author) where github_author;

create table pull_request (
  id            bigint generated always as identity primary key,
  project_id    bigint      not null references project (id) on delete cascade,
  repository_id bigint      not null,
  repository    text        not null,
  number        bigint      not null check (number > 0),
  title         text        not null,
  state         text        not null check (state in ('OPEN', 'CLOSED', 'MERGED')),
  draft         boolean     not null,
  head_ref      text        not null,
  base_ref      text        not null,
  head_sha      text        not null,
  checks        text        not null check (checks in ('NONE', 'PENDING', 'SUCCESS', 'FAILURE')),
  disconnected  boolean     not null default false,
  updated_at    timestamptz not null,
  merged_at     timestamptz,
  unique (project_id, repository_id, number)
);

create table ticket_pull_request (
  ticket_id       bigint not null references ticket (id) on delete cascade,
  pull_request_id bigint not null references pull_request (id) on delete cascade,
  primary key (ticket_id, pull_request_id)
);
create index ix_link_pr on ticket_pull_request (pull_request_id);
