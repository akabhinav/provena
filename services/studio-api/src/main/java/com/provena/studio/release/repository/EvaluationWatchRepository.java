package com.provena.studio.release.repository;

import com.provena.studio.release.model.RunningEvaluation;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Remembers which evaluations are still running. */
@Repository
public class EvaluationWatchRepository {

  private final JdbcClient jdbc;

  public EvaluationWatchRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public void add(RunningEvaluation evaluation) {
    jdbc.sql(
            """
            insert into evaluation_watch (evaluation_id, tenant_id, agent_id, version)
            values (:evaluationId, :tenantId, :agentId, :version)
            """)
        .param("evaluationId", evaluation.evaluationId())
        .param("tenantId", evaluation.tenantId())
        .param("agentId", evaluation.agentId())
        .param("version", evaluation.version())
        .update();
  }

  public List<RunningEvaluation> findAll(int limit) {
    return jdbc.sql("select * from evaluation_watch order by created_at limit :limit")
        .param("limit", limit)
        .query((row, number) ->
            new RunningEvaluation(
                row.getObject("evaluation_id", UUID.class),
                row.getObject("tenant_id", UUID.class),
                row.getObject("agent_id", UUID.class),
                row.getInt("version")))
        .list();
  }

  public void remove(UUID evaluationId) {
    jdbc.sql("delete from evaluation_watch where evaluation_id = :evaluationId")
        .param("evaluationId", evaluationId)
        .update();
  }
}
