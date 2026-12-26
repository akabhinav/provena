-- Keys that customers bring for model providers. They are locked with the master key, and opened only
-- for a call.
create table own_key (
  tenant_id  uuid not null,
  provider   text not null,
  locked_key bytea not null,
  ending     text not null,
  added_at   timestamptz not null default now(),
  primary key (tenant_id, provider)
);
call protect_tenant_table('own_key');

-- Such a call is paid to the provider by the customer, not by us.
alter table usage_record add column own_key boolean not null default false;
