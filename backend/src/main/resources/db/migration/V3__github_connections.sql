-- GitHub repository connections with encrypted tokens (docs/spec/data-model.md)

create table github_connection (
  id               bigint generated always as identity primary key,
  project_id       bigint      not null references project (id) on delete cascade,
  repository_id    bigint      not null,
  repository       text        not null,
  token_ciphertext bytea,
  nonce            bytea,
  generation       bigint      not null default 1,
  baseline_at      timestamptz,
  cursor_at        timestamptz,
  last_success_at  timestamptz,
  next_attempt_at  timestamptz,
  failures         integer     not null default 0,
  error_code       text,
  unique (project_id, repository_id),
  check ((token_ciphertext is null and nonce is null) or
         (token_ciphertext is not null and nonce is not null and octet_length(nonce) = 12))
);
create unique index uq_project_repository on github_connection (project_id, lower(repository));
