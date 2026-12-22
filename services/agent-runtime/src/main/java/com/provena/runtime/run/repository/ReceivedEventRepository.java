package com.provena.runtime.run.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Remembers every outside event, so that one event starts one run. */
@Repository
public class ReceivedEventRepository {

  private final JdbcClient jdbc;

  public ReceivedEventRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /** Returns the run of an earlier delivery, or nothing if this event is new. */
  public Optional<UUID> saveOrFindRun(UUID tenantId, UUID agentId, String eventKey, UUID runId) {
    int added =
        jdbc.sql(
                """
                insert into received_event (tenant_id, agent_id, event_key, run_id)
                values (:tenantId, :agentId, :eventKey, :runId)
                on conflict do nothing
                """)
            .param("tenantId", tenantId)
            .param("agentId", agentId)
            .param("eventKey", eventKey)
            .param("runId", runId)
            .update();
    return added == 1 ? Optional.empty() : Optional.of(findRun(tenantId, agentId, eventKey));
  }

  private UUID findRun(UUID tenantId, UUID agentId, String eventKey) {
    return jdbc.sql(
            """
            select run_id from received_event
            where tenant_id = :tenantId and agent_id = :agentId and event_key = :eventKey
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .param("eventKey", eventKey)
        .query(UUID.class)
        .single();
  }
}
