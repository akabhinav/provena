-- An app where a person signs in gives rights that can end. Then an admin has to sign in again.
alter table connection add column needs_sign_in boolean not null default false;

-- A sign-in that has begun. The person is at the page of the app and comes back with the same state.
create table app_sign_in (
  tenant_id   uuid not null,
  state_hash  text not null,
  user_id     text not null,
  locked      bytea not null,
  expires_at  timestamptz not null,
  primary key (tenant_id, state_hash)
);
call protect_tenant_table('app_sign_in');
