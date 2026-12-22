create table audit_event (
  event_id    bigint generated always as identity,
  tenant_id   uuid not null,
  happened_at timestamptz not null default now(),
  actor       text not null,
  action      text not null,
  subject     text not null,
  details     jsonb not null default '{}',
  primary key (tenant_id, event_id)
);
create index audit_event_by_time on audit_event (tenant_id, happened_at desc);
call protect_tenant_table('audit_event');
-- Nobody can rewrite history, not even a service with a bug.
revoke update, delete on audit_event from provena_app;
