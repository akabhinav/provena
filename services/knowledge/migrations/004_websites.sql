-- A whole website as a source. Its pages are normal sources that come and go with the site.
create table website (
  tenant_id     uuid not null,
  website_id    uuid not null,
  collection_id uuid not null,
  address       text not null,
  most_pages    int not null check (most_pages between 1 and 1000),
  problem       text,
  read_at       timestamptz,
  created_at    timestamptz not null default now(),
  primary key (tenant_id, website_id),
  unique (tenant_id, collection_id, address),
  foreign key (tenant_id, collection_id) references collection on delete cascade
);
call protect_tenant_table('website');

alter table source add column website_id uuid;
alter table source add constraint source_of_website
  foreign key (tenant_id, website_id) references website on delete cascade;
create index source_by_website on source (tenant_id, website_id) where website_id is not null;

-- "Load this collection every so many days." IDs only, like load_job.
create table load_plan (
  tenant_id     uuid not null,
  collection_id uuid not null,
  days          int not null check (days between 1 and 366),
  next_at       timestamptz not null,
  primary key (tenant_id, collection_id)
);
create index load_plan_by_time on load_plan (next_at);
grant select, insert, update, delete on load_plan to provena_app;
