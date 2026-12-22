-- Shared by every service. One call protects a table that has a tenant_id.

create function current_tenant() returns uuid
  language sql stable
  return nullif(current_setting('app.tenant_id', true), '')::uuid;

-- Without an open tenant session, current_tenant() is null and no row matches.
create procedure protect_tenant_table(table_name regclass)
  language plpgsql as $$
begin
  execute format('alter table %s enable row level security', table_name);
  execute format('alter table %s force row level security', table_name);
  execute format(
    'create policy same_tenant on %s using (tenant_id = current_tenant()) with check (tenant_id = current_tenant())',
    table_name);
  execute format('grant select, insert, update, delete on %s to provena_app', table_name);
end $$;

do $$
begin
  execute format('grant usage on schema %I to provena_app', current_schema());
end $$;
