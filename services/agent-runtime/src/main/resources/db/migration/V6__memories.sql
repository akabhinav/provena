-- What agents keep from one run to the next. The text is locked, so nobody can read it here.
create table agent_memory (
  tenant_id       uuid not null,
  memory_id       uuid not null,
  agent_id        uuid not null,
  agent_name      text not null,
  kind            text not null check (kind in ('FACTS', 'LESSONS', 'PEOPLE', 'CASES')),
  -- Only runs of this person may read it. Without an owner, all runs of the agent may.
  owner           text,
  is_shared       boolean not null,
  is_from_outside boolean not null,
  content         bytea not null,
  run_id          uuid,
  confirmed_by    text,
  created_at      timestamptz not null default now(),
  expires_at      timestamptz,
  primary key (tenant_id, memory_id)
);
call protect_tenant_table('agent_memory');
create index agent_memory_by_agent on agent_memory (tenant_id, agent_id, created_at desc);
create index agent_memory_shared on agent_memory (tenant_id, created_at desc) where is_shared;

-- Agents of other platforms come in through a channel of their own.
alter table channel drop constraint channel_kind_check;
alter table channel add constraint channel_kind_check
  check (kind in ('WEBHOOK', 'EMAIL', 'SLACK', 'A2A'));
