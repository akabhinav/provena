-- Packages are meant to be seen by every company, so this table has no tenant policy.
create table package (
  package_id       uuid primary key,
  publisher_tenant uuid not null,
  publisher_name   text not null,
  short_name       text not null,
  version          int not null,
  summary          text not null,
  signed           jsonb not null,
  status           text not null default 'IN_REVIEW' check (status in ('IN_REVIEW', 'LISTED', 'BLOCKED')),
  installs         int not null default 0,
  created_at       timestamptz not null default now(),
  unique (publisher_tenant, short_name, version)
);
grant select, insert, update on package to provena_app;
