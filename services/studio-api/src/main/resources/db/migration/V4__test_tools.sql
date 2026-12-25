-- Test cases can come from documents and from tables now.
alter table test_case drop constraint test_case_origin_check;
alter table test_case add constraint test_case_origin_check
  check (origin in ('PERSON', 'COPILOT', 'RUN', 'TEMPLATE', 'DOCUMENT', 'TABLE'));

-- Keys with which a build pipeline tests one agent. Only a hash is kept, so a key cannot be read again.
create table pipeline_key (
  tenant_id   uuid not null,
  key_id      uuid not null,
  agent_id    uuid not null,
  name        text not null,
  secret_hash bytea not null,
  created_by  text not null,
  created_at  timestamptz not null default now(),
  last_used   timestamptz,
  primary key (tenant_id, key_id)
);
call protect_tenant_table('pipeline_key');
