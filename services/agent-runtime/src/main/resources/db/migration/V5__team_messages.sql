-- What the agents of one case say to each other. The words themselves are in the object storage.
create table team_message (
  tenant_id   uuid not null,
  message_id  uuid not null,
  case_run_id uuid not null,
  kind        text not null,
  from_agent  text not null,
  to_agent    text not null,
  from_run_id uuid not null,
  to_run_id   uuid,
  content     jsonb not null,
  answer      jsonb,
  status      text not null,
  -- The run and step that got this note. One note goes to one reader only.
  read_by     text,
  -- The wall clock, because several messages can be saved in one transaction.
  sent_at     timestamptz not null default clock_timestamp(),
  answered_at timestamptz,
  primary key (tenant_id, message_id)
);
call protect_tenant_table('team_message');
create index team_message_by_case on team_message (tenant_id, case_run_id, sent_at);

-- The runs of a team are found by the run that waits for them.
create index run_by_parent on run (tenant_id, parent_run_id) where parent_run_id is not null;
