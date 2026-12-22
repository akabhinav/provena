-- The cell says in which copy of the platform a company lives. There is one cell for now.
create table tenant (
  tenant_id  uuid primary key,
  name       text not null,
  cell       text not null default 'main',
  created_at timestamptz not null default now()
);
call protect_tenant_table('tenant');

create table agent (
  tenant_id    uuid not null,
  agent_id     uuid not null,
  short_name   text not null,
  draft        jsonb not null,
  -- Grows with every save. Two people who edit at the same time cannot overwrite each other.
  revision     int not null default 1,
  created_by   text not null,
  created_at   timestamptz not null default now(),
  updated_at   timestamptz not null default now(),
  primary key (tenant_id, agent_id),
  unique (tenant_id, short_name)
);
call protect_tenant_table('agent');

create table agent_version (
  tenant_id     uuid not null,
  agent_id      uuid not null,
  version       int not null,
  bundle        jsonb not null,
  status        text not null check (status in ('TESTING', 'PASSED', 'FAILED', 'PUBLISHED')),
  note          text not null,
  evaluation_id uuid not null,
  cases         jsonb not null,
  report        jsonb,
  score         double precision,
  problems      jsonb not null default '[]',
  created_by    text not null,
  created_at    timestamptz not null default now(),
  primary key (tenant_id, agent_id, version),
  foreign key (tenant_id, agent_id) references agent
);
call protect_tenant_table('agent_version');

create table live_agent (
  tenant_id    uuid not null,
  agent_id     uuid not null,
  live_version int not null,
  mode         text not null check (mode in ('SUGGEST', 'LIVE')),
  paused       boolean not null default false,
  updated_at   timestamptz not null default now(),
  primary key (tenant_id, agent_id),
  foreign key (tenant_id, agent_id, live_version) references agent_version
);
call protect_tenant_table('live_agent');

create table test_case (
  tenant_id  uuid not null,
  case_id    uuid not null,
  agent_id   uuid not null,
  content    jsonb not null,
  origin     text not null check (origin in ('PERSON', 'COPILOT', 'RUN', 'TEMPLATE')),
  confirmed  boolean not null,
  created_at timestamptz not null default now(),
  primary key (tenant_id, case_id),
  foreign key (tenant_id, agent_id) references agent
);
create index test_case_by_agent on test_case (tenant_id, agent_id, created_at);
call protect_tenant_table('test_case');

-- "This service must hear about this agent." The sender reads the newest state when it sends,
-- so a late message can never bring back an old version. IDs only.
create table release_outbox (
  tenant_id  uuid not null,
  agent_id   uuid not null,
  target     text not null check (target in ('RUNTIME', 'TOOLS')),
  change     bigint generated always as identity,
  created_at timestamptz not null default now(),
  primary key (tenant_id, agent_id, target)
);
grant select, insert, update, delete on release_outbox to provena_app;

-- Evaluations that are still running. IDs only.
create table evaluation_watch (
  evaluation_id uuid primary key,
  tenant_id     uuid not null,
  agent_id      uuid not null,
  version       int not null,
  created_at    timestamptz not null default now()
);
grant select, insert, delete on evaluation_watch to provena_app;
