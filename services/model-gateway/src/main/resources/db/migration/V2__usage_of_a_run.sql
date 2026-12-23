-- Finds what one run has used. A custom agent asks for models itself, so only this table knows.
create index usage_by_run on usage_record (tenant_id, run_id);
