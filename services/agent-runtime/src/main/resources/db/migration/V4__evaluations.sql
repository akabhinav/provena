create table evaluation (
  tenant_id     uuid not null,
  evaluation_id uuid not null,
  request       jsonb not null,
  finished      boolean not null default false,
  created_at    timestamptz not null default now(),
  primary key (tenant_id, evaluation_id)
);
call protect_tenant_table('evaluation');

create table evaluation_result (
  tenant_id     uuid not null,
  evaluation_id uuid not null,
  case_id       uuid not null,
  result        jsonb not null,
  primary key (tenant_id, evaluation_id, case_id)
);
call protect_tenant_table('evaluation_result');
