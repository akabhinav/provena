-- One row for each outside event. The unique key is what makes a repeated webhook harmless.
create table received_event (
  tenant_id   uuid not null,
  agent_id    uuid not null,
  event_key   text not null,
  run_id      uuid not null,
  received_at timestamptz not null default now(),
  primary key (tenant_id, agent_id, event_key)
);
call protect_tenant_table('received_event');

-- Partitioned by month, so old runs can be dropped in one step instead of deleted row by row.
create table run (
  tenant_id       uuid not null,
  run_id          uuid not null,
  created_at      timestamptz not null default now(),
  agent_id        uuid not null,
  version         int not null,
  agent_name      text not null,
  mode            text not null,
  origin          text not null,
  started_by      jsonb not null,
  is_for_user     boolean not null,
  status          text not null default 'QUEUED',
  title           text not null,
  input           jsonb not null,
  answer          jsonb,
  reason          text,
  conversation_id uuid,
  parent_run_id   uuid,
  reply_to        jsonb,
  tokens          bigint not null default 0,
  cost            numeric(18, 6) not null default 0,
  currency        text not null,
  finished_at     timestamptz,
  primary key (tenant_id, run_id, created_at)
) partition by range (created_at);
call protect_tenant_table('run');
create index run_by_time on run (tenant_id, created_at desc);
create index run_by_agent on run (tenant_id, agent_id, created_at desc);
create index run_by_conversation on run (tenant_id, conversation_id, created_at) where conversation_id is not null;

create table run_step (
  tenant_id   uuid not null,
  run_id      uuid not null,
  step_key    text not null,
  created_at  timestamptz not null default now(),
  kind        text not null,
  title       text not null,
  status      text not null,
  input       jsonb,
  output      jsonb,
  tokens      bigint not null default 0,
  cost        numeric(18, 6) not null default 0,
  millis      bigint not null default 0,
  primary key (tenant_id, run_id, step_key, created_at)
) partition by range (created_at);
call protect_tenant_table('run_step');

-- The app user may not create tables, so this one job runs with the owner's rights.
create function ensure_partitions() returns void
  language plpgsql security definer as $$
declare
  parent text;
  month date;
begin
  foreach parent in array array['run', 'run_step'] loop
    for ahead in 0..2 loop
      month := (date_trunc('month', now() at time zone 'utc') + make_interval(months => ahead))::date;
      execute format(
        'create table if not exists %I partition of %I for values from (%L) to (%L)',
        parent || '_' || to_char(month, 'YYYY_MM'), parent,
        month::timestamp at time zone 'utc', (month + interval '1 month')::timestamp at time zone 'utc');
    end loop;
  end loop;
end $$;
do $$
begin
  -- A fixed search path stops a caller from swapping in its own tables.
  execute format('alter function ensure_partitions() set search_path = %I, pg_temp', current_schema());
end $$;
revoke all on function ensure_partitions() from public;
grant execute on function ensure_partitions() to provena_app;
select ensure_partitions();

-- Runs that wait to start, and runs that are active. It holds only IDs, so workers can read all tenants.
create table run_queue (
  tenant_id  uuid not null,
  run_id     uuid not null primary key,
  agent_id   uuid not null,
  created_at timestamptz not null default now(),
  started_at timestamptz
);
create index run_queue_waiting on run_queue (tenant_id, created_at) where started_at is null;
create index run_queue_active on run_queue (tenant_id, agent_id) where started_at is not null;
grant select, insert, update, delete on run_queue to provena_app;
