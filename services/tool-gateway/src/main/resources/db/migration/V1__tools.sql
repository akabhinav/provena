create table connection (
  tenant_id     uuid not null,
  connection_id uuid not null,
  name          text not null,
  kind          text not null check (kind in ('REST', 'MCP', 'SANDBOX')),
  address       text not null,
  login         jsonb not null,
  secret        bytea,
  created_at    timestamptz not null default now(),
  primary key (tenant_id, connection_id),
  unique (tenant_id, name)
);
call protect_tenant_table('connection');

create table tool (
  tenant_id     uuid not null,
  name          text not null,
  connection_id uuid not null,
  description   text not null,
  input_schema  jsonb not null,
  risk          text not null check (risk in ('READ', 'WRITE', 'MONEY')),
  outside_text  boolean not null,
  required_role text,
  route         jsonb not null,
  primary key (tenant_id, name),
  foreign key (tenant_id, connection_id) references connection on delete cascade
);
call protect_tenant_table('tool');

-- One row for each write. "sending" is saved before the app is called, so a crash leaves proof.
create table tool_call (
  tenant_id   uuid not null,
  call_id     text not null,
  run_id      uuid not null,
  agent_id    uuid not null,
  tool        text not null,
  fingerprint text not null,
  status      text not null check (status in ('SENDING', 'FINISHED', 'CHECK')),
  outcome     jsonb,
  amount      numeric(18, 2) not null default 0,
  day         date not null,
  sent_at     timestamptz not null default now(),
  finished_at timestamptz,
  primary key (tenant_id, call_id)
);
call protect_tenant_table('tool_call');

-- What each agent has spent with each tool today. "reserved" is money on its way.
create table daily_total (
  tenant_id uuid not null,
  agent_id  uuid not null,
  tool      text not null,
  day       date not null,
  spent     numeric(18, 2) not null default 0,
  reserved  numeric(18, 2) not null default 0,
  primary key (tenant_id, agent_id, tool, day)
);
call protect_tenant_table('daily_total');
