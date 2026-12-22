-- One row per paid call. Budgets in Valkey can always be rebuilt from here.
create table usage_record (
  tenant_id     uuid not null,
  usage_id      bigint generated always as identity,
  agent_id      uuid,
  run_id        uuid,
  model         text not null,
  provider      text not null,
  input_tokens  bigint not null,
  output_tokens bigint not null,
  cost          numeric(18, 6) not null,
  currency      text not null,
  used_at       timestamptz not null default now(),
  primary key (tenant_id, usage_id)
);
create index usage_by_day on usage_record (tenant_id, used_at);
call protect_tenant_table('usage_record');

-- The models that an agent version met during its release tests. Live runs may use only these.
create table tested_model (
  tenant_id uuid not null,
  agent_id  uuid not null,
  version   int not null,
  model     text not null,
  primary key (tenant_id, agent_id, version, model)
);
call protect_tenant_table('tested_model');

create table token_limits (
  tenant_id         uuid primary key,
  tokens_per_day    bigint not null check (tokens_per_day > 0),
  tokens_per_minute bigint not null check (tokens_per_minute > 0),
  agent_tokens_per_day bigint not null check (agent_tokens_per_day > 0)
);
call protect_tenant_table('token_limits');
