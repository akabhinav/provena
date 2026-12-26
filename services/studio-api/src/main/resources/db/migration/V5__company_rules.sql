-- What every agent of a company must follow. A version keeps the rules it was tested with.
create table company_rules (
  tenant_id  uuid primary key,
  text       text not null,
  changed_by text not null,
  changed_at timestamptz not null default now()
);
call protect_tenant_table('company_rules');
