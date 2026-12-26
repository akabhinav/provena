-- People write to an agent with WhatsApp. "account" is the ID of the company's own number at Meta.
alter table channel drop constraint channel_kind_check;
alter table channel add constraint channel_kind_check
  check (kind in ('WEBHOOK', 'EMAIL', 'SLACK', 'A2A', 'WEBSITE', 'WHATSAPP'));
alter table channel add column account text;
alter table channel add constraint whatsapp_needs_account
  check (kind <> 'WHATSAPP' or (account is not null and bot_token is not null));
drop index run_of_website;
create index run_of_visitor on run (tenant_id, agent_id, origin, created_at)
  where origin in ('WEBSITE', 'WHATSAPP');
