create role provena_owner login password 'provena_owner';
create role provena_app login password 'provena_app';
grant create on database provena to provena_owner;
create extension if not exists vector;
grant usage, create on schema public to provena_owner;
