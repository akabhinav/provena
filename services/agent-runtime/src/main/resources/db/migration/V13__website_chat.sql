-- Visitors of a website talk with an agent. Nobody signs in there, so each channel has a daily end.
alter table channel drop constraint channel_kind_check;
alter table channel add constraint channel_kind_check
  check (kind in ('WEBHOOK', 'EMAIL', 'SLACK', 'A2A', 'WEBSITE'));
alter table channel add column most_per_day int check (most_per_day between 1 and 100000);
create index run_of_website on run (tenant_id, agent_id, created_at) where origin = 'WEBSITE';
