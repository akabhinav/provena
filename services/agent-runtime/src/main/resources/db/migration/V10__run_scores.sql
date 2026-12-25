-- What the AI judge measured in a run. The reason names facts of the run, so it is kept as long as the run.
create table run_score (
  tenant_id  uuid not null,
  run_id     uuid not null,
  metric     text not null,
  agent_id   uuid not null,
  version    int not null,
  mode       text not null,
  score      double precision not null check (score between 0 and 1),
  min_score  double precision,
  reason     text not null,
  created_at timestamptz not null default now(),
  primary key (tenant_id, run_id, metric)
);
call protect_tenant_table('run_score');
create index run_score_by_agent on run_score (tenant_id, agent_id, created_at desc);
