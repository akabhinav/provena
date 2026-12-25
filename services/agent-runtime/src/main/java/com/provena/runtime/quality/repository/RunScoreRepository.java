package com.provena.runtime.quality.repository;

import com.provena.contract.evaluation.MetricScore;
import com.provena.runtime.run.model.RunRow;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores how well each run did in each metric. */
@Repository
public class RunScoreRepository {

  private final JdbcClient jdbc;

  public RunScoreRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public void save(UUID tenantId, RunRow run, MetricScore score) {
    jdbc.sql(
            """
            insert into run_score
              (tenant_id, run_id, metric, agent_id, version, mode, score, min_score, reason)
            values (:tenantId, :runId, :metric, :agentId, :version, :mode, :score, :minScore, :reason)
            on conflict do nothing
            """)
        .param("tenantId", tenantId)
        .param("runId", run.runId())
        .param("metric", score.metric())
        .param("agentId", run.agentId())
        .param("version", run.version())
        .param("mode", run.mode().name())
        .param("score", score.score())
        .param("minScore", score.minScore(), Types.DOUBLE)
        .param("reason", score.reason())
        .update();
  }

  public List<MetricScore> findOfRun(UUID tenantId, UUID runId) {
    return jdbc.sql(
            """
            select * from run_score
            where tenant_id = :tenantId and run_id = :runId
            order by score, metric
            """)
        .param("tenantId", tenantId)
        .param("runId", runId)
        .query(RunScoreRepository::toScore)
        .list();
  }

  private static MetricScore toScore(ResultSet row, int number) throws SQLException {
    return new MetricScore(
        row.getString("metric"),
        row.getDouble("score"),
        row.getObject("min_score", Double.class),
        row.getString("reason"));
  }
}
