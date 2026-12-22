package com.provena.studio.release.repository;

import com.provena.contract.evaluation.EvaluationReport;
import com.provena.contract.evaluation.TestCase;
import com.provena.spec.AgentBundle;
import com.provena.spec.SpecJson;
import com.provena.studio.release.model.AgentVersion;
import com.provena.studio.release.model.RunningEvaluation;
import com.provena.studio.release.rules.ReleaseRules.Verdict;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores versions. The content of a version never changes after it is made. */
@Repository
public class VersionRepository {

  private final JdbcClient jdbc;

  public VersionRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /** The row lock on the agent gives each version its own number. */
  public int nextNumber(UUID tenantId, UUID agentId) {
    jdbc.sql("select 1 from agent where tenant_id = :tenantId and agent_id = :agentId for update")
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .query(Integer.class)
        .single();
    return jdbc.sql(
            """
            select coalesce(max(version), 0) + 1
            from agent_version
            where tenant_id = :tenantId and agent_id = :agentId
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .query(Integer.class)
        .single();
  }

  public void add(UUID tenantId, AgentVersion version) {
    jdbc.sql(
            """
            insert into agent_version
              (tenant_id, agent_id, version, bundle, status, note, evaluation_id, cases, created_by)
            values
              (:tenantId, :agentId, :version, cast(:bundle as jsonb), :status, :note, :evaluationId,
               cast(:cases as jsonb), :createdBy)
            """)
        .param("tenantId", tenantId)
        .param("agentId", version.bundle().agentId())
        .param("version", version.bundle().version())
        .param("bundle", SpecJson.write(version.bundle()))
        .param("status", version.status().name())
        .param("note", version.note())
        .param("evaluationId", version.evaluationId())
        .param("cases", SpecJson.write(version.cases()))
        .param("createdBy", version.createdBy())
        .update();
  }

  public void saveResult(
      UUID tenantId, RunningEvaluation evaluation, EvaluationReport report, Verdict verdict) {
    jdbc.sql(
            """
            update agent_version
            set status = :status, report = cast(:report as jsonb), score = :score,
                problems = cast(:problems as jsonb)
            where tenant_id = :tenantId and agent_id = :agentId and version = :version
              and status = 'TESTING'
            """)
        .param("status", verdict.isPassed() ? "PASSED" : "FAILED")
        .param("report", SpecJson.write(report))
        .param("score", verdict.score())
        .param("problems", SpecJson.write(verdict.problems()))
        .param("tenantId", tenantId)
        .param("agentId", evaluation.agentId())
        .param("version", evaluation.version())
        .update();
  }

  /** Returns false if the version has not passed its tests. */
  public boolean markPublished(UUID tenantId, UUID agentId, int version) {
    return jdbc.sql(
                """
                update agent_version set status = 'PUBLISHED'
                where tenant_id = :tenantId and agent_id = :agentId and version = :version
                  and status in ('PASSED', 'PUBLISHED')
                """)
            .param("tenantId", tenantId)
            .param("agentId", agentId)
            .param("version", version)
            .update()
        == 1;
  }

  public Optional<AgentVersion> find(UUID tenantId, UUID agentId, int version) {
    return jdbc.sql(
            """
            select * from agent_version
            where tenant_id = :tenantId and agent_id = :agentId and version = :version
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .param("version", version)
        .query(VersionRepository::toVersion)
        .optional();
  }

  public List<AgentVersion> findAll(UUID tenantId, UUID agentId) {
    return jdbc.sql(
            """
            select * from agent_version
            where tenant_id = :tenantId and agent_id = :agentId
            order by version desc
            limit 100
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .query(VersionRepository::toVersion)
        .list();
  }

  private static AgentVersion toVersion(ResultSet row, int number) throws SQLException {
    String report = row.getString("report");
    return new AgentVersion(
        SpecJson.read(row.getString("bundle"), AgentBundle.class),
        AgentVersion.Status.valueOf(row.getString("status")),
        row.getString("note"),
        row.getObject("evaluation_id", UUID.class),
        List.of(SpecJson.read(row.getString("cases"), TestCase[].class)),
        report == null ? null : SpecJson.read(report, EvaluationReport.class),
        (Double) row.getObject("score"),
        List.of(SpecJson.read(row.getString("problems"), String[].class)),
        row.getString("created_by"),
        row.getTimestamp("created_at").toInstant());
  }
}
