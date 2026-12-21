-- Whether the check runs of a pull request's head still have to be read after it is closed (docs/spec/data-model.md)

alter table pull_request add column checks_due boolean not null default true;
