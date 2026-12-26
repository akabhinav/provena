-- The most that a company wants to spend on models in a month. IDs and numbers only, so the job
-- that warns can read all tenants.
create table money_limit (
  tenant_id  uuid primary key,
  per_month  numeric(18, 2) not null check (per_month > 0),
  currency   text not null,
  warn_at    int not null check (warn_at between 1 and 99),
  -- The month (its first day) and the level that people were told about, so nobody hears it twice.
  told_month date,
  told_level text
);
grant select, insert, update, delete on money_limit to provena_app;
