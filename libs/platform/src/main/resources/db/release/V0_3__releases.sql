-- Used by services that keep their own copy of published agents.
create table released_agent (
  tenant_id         uuid not null,
  agent_id          uuid not null,
  version           int not null,
  agent_name        text not null,
  bundle            jsonb not null,
  approved_for_live boolean not null,
  received_at       timestamptz not null default now(),
  primary key (tenant_id, agent_id, version)
);
call protect_tenant_table('released_agent');

create table deployment (
  tenant_id    uuid not null,
  agent_id     uuid not null,
  live_version int not null,
  mode         text not null check (mode in ('SUGGEST', 'LIVE')),
  paused       boolean not null default false,
  primary key (tenant_id, agent_id),
  foreign key (tenant_id, agent_id, live_version) references released_agent
);
call protect_tenant_table('deployment');
