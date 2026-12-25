-- A trial lets an agent work through old cases. It reads the real apps, but changes nothing.
create table trial (
  tenant_id  uuid not null,
  trial_id   uuid not null,
  agent_id   uuid not null,
  version    int not null,
  name       text not null,
  started_by text not null,
  created_at timestamptz not null default now(),
  primary key (tenant_id, trial_id)
);
call protect_tenant_table('trial');
create index trial_by_agent on trial (tenant_id, agent_id, created_at desc);

-- One old case. What people decided then lives in object storage, like all content.
create table trial_case (
  tenant_id   uuid not null,
  trial_id    uuid not null,
  run_id      uuid not null,
  position    int not null,
  people_did  jsonb not null,
  verdict     text check (verdict in ('SAME', 'DIFFERENT', 'AGENT_BETTER', 'PEOPLE_BETTER')),
  reason      text,
  -- Empty as long as only the AI judge has compared the two.
  decided_by  text,
  primary key (tenant_id, run_id)
);
call protect_tenant_table('trial_case');
create index trial_case_by_trial on trial_case (tenant_id, trial_id, position);

alter table run_queue add column is_trial boolean not null default false;
