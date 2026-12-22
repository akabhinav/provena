package com.provena.runtime.approval.repository;

import com.provena.runtime.approval.model.WaitingDecision;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Decisions on their way to the runs that wait for them. A crash cannot lose one. */
@Repository
public class DecisionOutboxRepository {

  private final JdbcClient jdbc;

  public DecisionOutboxRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public void add(WaitingDecision decision) {
    jdbc.sql(
            """
            insert into decision_outbox (approval_id, tenant_id, run_id)
            values (:approvalId, :tenantId, :runId)
            on conflict do nothing
            """)
        .param("approvalId", decision.approvalId())
        .param("tenantId", decision.tenantId())
        .param("runId", decision.runId())
        .update();
  }

  public List<WaitingDecision> findNext(int limit) {
    return jdbc.sql("select * from decision_outbox order by created_at limit :limit")
        .param("limit", limit)
        .query((row, number) ->
            new WaitingDecision(
                row.getObject("approval_id", UUID.class),
                row.getObject("tenant_id", UUID.class),
                row.getObject("run_id", UUID.class)))
        .list();
  }

  public void remove(UUID approvalId) {
    jdbc.sql("delete from decision_outbox where approval_id = :approvalId")
        .param("approvalId", approvalId)
        .update();
  }
}
