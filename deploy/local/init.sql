-- Runs once, when the database is new. The app user never owns a table, so row rules always apply.
create role provena_owner login password 'provena_owner';
create role provena_app login password 'provena_app';
grant create on database provena to provena_owner;
create extension if not exists vector;
create database keycloak;
