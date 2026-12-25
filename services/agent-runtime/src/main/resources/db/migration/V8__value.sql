-- What a case costs when a person does it. People enter these numbers, so the page can show how it counts.
create table work_by_hand (
  tenant_id            uuid not null,
  agent_id             uuid not null,
  minutes_per_case     numeric(8, 1) not null check (minutes_per_case > 0),
  minutes_per_approval numeric(8, 1) not null check (minutes_per_approval >= 0),
  cost_per_hour        numeric(12, 2) not null check (cost_per_hour >= 0),
  currency             text not null,
  changed_by           text not null,
  changed_at           timestamptz not null default now(),
  primary key (tenant_id, agent_id)
);
call protect_tenant_table('work_by_hand');
