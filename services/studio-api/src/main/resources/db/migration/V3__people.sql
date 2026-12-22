-- Names for the user IDs in the audit log and in runs. The accounts themselves live in Keycloak.
create table person (
  tenant_id uuid not null,
  user_id   text not null,
  name      text not null,
  primary key (tenant_id, user_id)
);
call protect_tenant_table('person');
