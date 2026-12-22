create table collection (
  tenant_id     uuid not null,
  collection_id uuid not null,
  name          text not null,
  description   text not null default '',
  -- Roles that may read it. An empty list means everybody in the company.
  readers       text[] not null default '{}',
  live_snapshot uuid,
  created_at    timestamptz not null default now(),
  primary key (tenant_id, collection_id),
  unique (tenant_id, name)
);
call protect_tenant_table('collection');

create table source (
  tenant_id     uuid not null,
  source_id     uuid not null,
  collection_id uuid not null,
  kind          text not null check (kind in ('FILE', 'PAGE')),
  title         text not null,
  link          text not null,
  readers       text[] not null default '{}',
  content       bytea,
  problem       text,
  loaded_at     timestamptz,
  created_at    timestamptz not null default now(),
  primary key (tenant_id, source_id),
  foreign key (tenant_id, collection_id) references collection on delete cascade
);
create index source_by_collection on source (tenant_id, collection_id);
call protect_tenant_table('source');

-- The text of a source at one moment. A source that did not change is not embedded again.
create table source_version (
  tenant_id    uuid not null,
  version_id   uuid not null,
  source_id    uuid not null,
  content_hash text not null,
  model        text not null,
  primary key (tenant_id, version_id),
  unique (tenant_id, source_id, content_hash, model),
  foreign key (tenant_id, source_id) references source on delete cascade
);
call protect_tenant_table('source_version');

create table passage (
  tenant_id  uuid not null,
  version_id uuid not null,
  position   int not null,
  heading    text not null,
  body       text not null,
  embedding  public.vector(512) not null,
  words      tsvector generated always as
             (to_tsvector('english', heading || ' ' || body)) stored,
  primary key (tenant_id, version_id, position),
  foreign key (tenant_id, version_id) references source_version on delete cascade
);
create index passage_by_meaning on passage using hnsw (embedding public.vector_cosine_ops);
create index passage_by_words on passage using gin (words);
call protect_tenant_table('passage');

-- A complete picture of a collection. Searches read the live one, so nobody sees half a load.
create table snapshot (
  tenant_id     uuid not null,
  snapshot_id   uuid not null,
  collection_id uuid not null,
  model         text not null,
  status        text not null check (status in ('READY', 'REFUSED')),
  problems      text[] not null default '{}',
  created_at    timestamptz not null default now(),
  primary key (tenant_id, snapshot_id),
  foreign key (tenant_id, collection_id) references collection on delete cascade
);
create index snapshot_by_collection on snapshot (tenant_id, collection_id, created_at desc);
call protect_tenant_table('snapshot');

create table snapshot_part (
  tenant_id   uuid not null,
  snapshot_id uuid not null,
  version_id  uuid not null,
  primary key (tenant_id, snapshot_id, version_id),
  foreign key (tenant_id, snapshot_id) references snapshot on delete cascade,
  foreign key (tenant_id, version_id) references source_version on delete cascade
);
call protect_tenant_table('snapshot_part');

-- "This question must find this source." A new snapshot goes live only if all of them pass.
create table search_test (
  tenant_id     uuid not null,
  test_id       uuid not null,
  collection_id uuid not null,
  question      text not null,
  source_id     uuid not null,
  primary key (tenant_id, test_id),
  foreign key (tenant_id, collection_id) references collection on delete cascade,
  foreign key (tenant_id, source_id) references source on delete cascade
);
call protect_tenant_table('search_test');

-- "Load this collection again." IDs only, so a worker can find work for every company.
create table load_job (
  tenant_id     uuid not null,
  collection_id uuid not null,
  change        bigint generated always as identity,
  tries         int not null default 0,
  run_after     timestamptz not null default now(),
  primary key (tenant_id, collection_id)
);
create index load_job_by_time on load_job (run_after);
grant select, insert, update, delete on load_job to provena_app;
