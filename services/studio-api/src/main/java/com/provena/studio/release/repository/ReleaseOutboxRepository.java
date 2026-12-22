package com.provena.studio.release.repository;

import com.provena.studio.release.model.ReleaseTask;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Remembers which services still have to hear about an agent. */
@Repository
public class ReleaseOutboxRepository {

  private final JdbcClient jdbc;

  public ReleaseOutboxRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /** Saved in the same transaction as the change itself, so the two can never disagree. */
  public void add(UUID tenantId, UUID agentId) {
    for (ReleaseTask.Target target : ReleaseTask.Target.values()) {
      jdbc.sql(
              """
              insert into release_outbox (tenant_id, agent_id, target)
              values (:tenantId, :agentId, :target)
              on conflict (tenant_id, agent_id, target) do update set change = default
              """)
          .param("tenantId", tenantId)
          .param("agentId", agentId)
          .param("target", target.name())
          .update();
    }
  }

  public List<ReleaseTask> findNext(int limit) {
    return jdbc.sql("select * from release_outbox order by created_at limit :limit")
        .param("limit", limit)
        .query((row, number) ->
            new ReleaseTask(
                row.getObject("tenant_id", UUID.class),
                row.getObject("agent_id", UUID.class),
                ReleaseTask.Target.valueOf(row.getString("target")),
                row.getLong("change")))
        .list();
  }

  /** If the agent changed again while we were sending, the task stays. */
  public void remove(ReleaseTask task) {
    jdbc.sql(
            """
            delete from release_outbox
            where tenant_id = :tenantId and agent_id = :agentId and target = :target and change = :change
            """)
        .param("tenantId", task.tenantId())
        .param("agentId", task.agentId())
        .param("target", task.target().name())
        .param("change", task.change())
        .update();
  }

  public boolean isSent(UUID tenantId, UUID agentId) {
    return jdbc.sql(
                "select count(*) from release_outbox where tenant_id = :tenantId and agent_id = :agentId")
            .param("tenantId", tenantId)
            .param("agentId", agentId)
            .query(Integer.class)
            .single()
        == 0;
  }
}
