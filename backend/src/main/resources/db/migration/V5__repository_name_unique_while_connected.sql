-- A disconnected repository no longer reserves its name, so a recreated one can be connected (docs/spec/data-model.md)

drop index uq_project_repository;
create unique index uq_project_repository on github_connection (project_id, lower(repository))
  where token_ciphertext is not null;
