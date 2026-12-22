create table channel (
  tenant_id  uuid not null,
  channel_id uuid not null,
  agent_id   uuid not null,
  kind       text not null check (kind in ('WEBHOOK', 'EMAIL', 'SLACK')),
  name       text not null,
  secret     bytea not null,
  bot_token  bytea,
  allowed_senders text[] not null default '{}',
  created_at timestamptz not null default now(),
  primary key (tenant_id, channel_id)
);
call protect_tenant_table('channel');

-- An outside event has no signed-in tenant yet, so this table finds it. IDs only.
create table channel_directory (
  channel_id uuid primary key,
  tenant_id  uuid not null
);
grant select, insert, delete on channel_directory to provena_app;
