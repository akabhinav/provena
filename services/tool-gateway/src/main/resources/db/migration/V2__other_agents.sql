-- Agents of other platforms are connected like apps (Agent2Agent protocol).
alter table connection drop constraint connection_kind_check;
alter table connection add constraint connection_kind_check
  check (kind in ('REST', 'MCP', 'SANDBOX', 'A2A'));
