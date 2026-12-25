-- How often the AI judge looks at real runs of an agent, and when people are told that it got worse.
create table live_check (
  tenant_id   uuid not null,
  agent_id    uuid not null,
  share       int not null check (share between 0 and 100),
  alert_below double precision check (alert_below between 0 and 1),
  changed_by  text not null,
  changed_at  timestamptz not null default now(),
  primary key (tenant_id, agent_id)
);
call protect_tenant_table('live_check');

-- A metric of an agent that fell below its limit. It ends by itself when the scores are good again.
create table quality_alert (
  tenant_id   uuid not null,
  alert_id    uuid not null,
  agent_id    uuid not null,
  agent_name  text not null,
  metric      text not null,
  average     double precision not null,
  alert_below double precision not null,
  started_at  timestamptz not null default now(),
  ended_at    timestamptz,
  primary key (tenant_id, alert_id)
);
call protect_tenant_table('quality_alert');
create unique index quality_alert_open on quality_alert (tenant_id, agent_id, metric) where ended_at is null;

-- Thumbs up or down from anybody who saw the answer.
create table run_feedback (
  tenant_id  uuid not null,
  run_id     uuid not null,
  user_id    text not null,
  user_name  text not null,
  agent_id   uuid not null,
  is_good    boolean not null,
  comment    text,
  created_at timestamptz not null default now(),
  primary key (tenant_id, run_id, user_id)
);
call protect_tenant_table('run_feedback');
create index run_feedback_by_agent on run_feedback (tenant_id, agent_id, created_at desc);

-- What a colleague decided after a close look. It counts more than a thumb and more than the judge.
create table run_review (
  tenant_id     uuid not null,
  run_id        uuid not null,
  agent_id      uuid not null,
  is_good       boolean not null,
  comment       text,
  reviewer_id   text not null,
  reviewer_name text not null,
  created_at    timestamptz not null default now(),
  primary key (tenant_id, run_id)
);
call protect_tenant_table('run_review');
create index run_review_by_agent on run_review (tenant_id, agent_id, created_at desc);
