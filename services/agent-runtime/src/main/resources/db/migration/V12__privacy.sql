-- How long a company keeps its runs. IDs and numbers only, so the nightly job can read all tenants.
create table keep_rule (
  tenant_id  uuid primary key,
  keep_days  int check (keep_days between 7 and 3650),
  changed_at timestamptz not null default now()
);
grant select, insert, update on keep_rule to provena_app;

-- Who asked to erase the data of a person, and when it was done. It names nobody, it only has IDs.
create table erasure (
  tenant_id    uuid not null,
  erasure_id   uuid not null,
  user_id      text not null,
  requested_by text not null,
  requested_at timestamptz not null default now(),
  runs         int not null default 0,
  finished_at  timestamptz,
  primary key (tenant_id, erasure_id)
);
grant select, insert, update on erasure to provena_app;
create index erasure_open on erasure (requested_at) where finished_at is null;
create index run_by_person on run (tenant_id, (started_by ->> 'userId'));
