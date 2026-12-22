create table approval (
  tenant_id        uuid not null,
  approval_id      uuid not null,
  run_id           uuid not null,
  agent_id         uuid not null,
  agent_version    int not null,
  agent_name       text not null,
  call_id          text not null,
  kind             text not null check (kind in ('APPROVAL', 'CHECK')),
  tool             text not null,
  arguments        jsonb not null,
  records          jsonb not null,
  reason           text not null,
  fingerprint      text not null,
  approver_role    text not null,
  requested_by     text not null,
  status           text not null default 'WAITING' check (status in ('WAITING', 'DECIDED')),
  verdict          text,
  comment          text,
  edited_arguments jsonb,
  decided_by       text,
  decided_at       timestamptz,
  created_at       timestamptz not null default now(),
  primary key (tenant_id, approval_id),
  -- A step that runs twice after a crash finds the card it already made.
  unique (tenant_id, call_id, kind, fingerprint)
);
create index approval_waiting on approval (tenant_id, created_at) where status = 'WAITING';
create index approval_by_agent on approval (tenant_id, agent_id, decided_at);
call protect_tenant_table('approval');

-- Decisions that the waiting run has not heard about yet. IDs only.
create table decision_outbox (
  approval_id uuid primary key,
  tenant_id   uuid not null,
  run_id      uuid not null,
  created_at  timestamptz not null default now()
);
grant select, insert, delete on decision_outbox to provena_app;

create table notice_target (
  tenant_id uuid not null,
  target_id uuid not null,
  role      text not null,
  kind      text not null check (kind in ('EMAIL', 'SLACK')),
  address   bytea not null,
  primary key (tenant_id, target_id)
);
call protect_tenant_table('notice_target');
