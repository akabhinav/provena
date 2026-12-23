package com.provena.runtime.run.repository;

import com.provena.platform.storage.ContentRef;
import com.provena.runtime.run.model.StepRow;
import com.provena.runtime.run.model.StepSummary;
import com.provena.spec.SpecJson;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores the timeline of each run. */
@Repository
public class StepRepository {

  private final JdbcClient jdbc;

  public StepRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /** A step that runs again after a crash replaces its first row. */
  public void save(UUID tenantId, StepRow step) {
    int changed =
        withValues(
                """
                update run_step
                set status = :status, output = cast(:output as jsonb), tokens = :tokens,
                    cost = :cost, millis = :millis
                where tenant_id = :tenantId and run_id = :runId and step_key = :key
                """,
                tenantId,
                step)
            .update();
    if (changed == 0) {
      withValues(
              """
              insert into run_step
                (tenant_id, run_id, step_key, kind, title, status, input, output, tokens, cost, millis)
              values (:tenantId, :runId, :key, :kind, :title, :status,
                      cast(:input as jsonb), cast(:output as jsonb), :tokens, :cost, :millis)
              """,
              tenantId,
              step)
          .param("kind", step.kind().name())
          .param("title", step.title())
          .param("input", step.input() == null ? null : SpecJson.write(step.input()), Types.VARCHAR)
          .update();
    }
  }

  public List<StepSummary> findAll(UUID tenantId, UUID runId) {
    return jdbc.sql(
            """
            select step_key, kind, title, status, tokens, cost, millis, created_at
            from run_step
            where tenant_id = :tenantId and run_id = :runId
            order by created_at
            """)
        .param("tenantId", tenantId)
        .param("runId", runId)
        .query((row, number) ->
            new StepSummary(
                row.getString("step_key"),
                StepSummary.StepKind.valueOf(row.getString("kind")),
                row.getString("title"),
                row.getString("status"),
                row.getLong("tokens"),
                row.getBigDecimal("cost"),
                row.getLong("millis"),
                row.getTimestamp("created_at").toInstant()))
        .list();
  }

  /** Returns the steps with where their content is. */
  public List<StepRow> findRows(UUID tenantId, UUID runId) {
    return jdbc.sql(
            """
            select * from run_step
            where tenant_id = :tenantId and run_id = :runId
            order by created_at
            """)
        .param("tenantId", tenantId)
        .param("runId", runId)
        .query(StepRepository::toRow)
        .list();
  }

  /** The steps of a run and of all runs that worked for it. */
  public List<StepRow> findRowsOfTeam(UUID tenantId, UUID runId) {
    return jdbc.sql(
            """
            with recursive team as (
              select cast(:runId as uuid) as run_id
              union
              select run.run_id from run
              join team on run.parent_run_id = team.run_id
              where run.tenant_id = :tenantId
            )
            select run_step.* from run_step
            join team on run_step.run_id = team.run_id
            where run_step.tenant_id = :tenantId
            order by run_step.created_at
            """)
        .param("tenantId", tenantId)
        .param("runId", runId)
        .query(StepRepository::toRow)
        .list();
  }

  private JdbcClient.StatementSpec withValues(String sql, UUID tenantId, StepRow step) {
    return jdbc.sql(sql)
        .param("tenantId", tenantId)
        .param("runId", step.runId())
        .param("key", step.key())
        .param("status", step.status())
        .param(
            "output", step.output() == null ? null : SpecJson.write(step.output()), Types.VARCHAR)
        .param("tokens", step.tokens())
        .param("cost", step.cost())
        .param("millis", step.millis());
  }

  private static StepRow toRow(ResultSet row, int number) throws SQLException {
    String input = row.getString("input");
    String output = row.getString("output");
    return new StepRow(
        row.getObject("run_id", UUID.class),
        row.getString("step_key"),
        StepSummary.StepKind.valueOf(row.getString("kind")),
        row.getString("title"),
        row.getString("status"),
        input == null ? null : SpecJson.read(input, ContentRef.class),
        output == null ? null : SpecJson.read(output, ContentRef.class),
        row.getLong("tokens"),
        row.getBigDecimal("cost"),
        row.getLong("millis"));
  }
}
