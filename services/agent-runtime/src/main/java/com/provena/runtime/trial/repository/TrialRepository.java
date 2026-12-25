package com.provena.runtime.trial.repository;

import com.provena.platform.storage.ContentRef;
import com.provena.runtime.trial.model.TrialCaseRow;
import com.provena.runtime.trial.model.TrialRow;
import com.provena.runtime.trial.model.Verdict;
import com.provena.spec.SpecJson;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores trials and how each old case went. */
@Repository
public class TrialRepository {

  private final JdbcClient jdbc;

  public TrialRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public void save(UUID tenantId, TrialRow trial) {
    jdbc.sql(
            """
            insert into trial (tenant_id, trial_id, agent_id, version, name, started_by)
            values (:tenantId, :trialId, :agentId, :version, :name, :startedBy)
            """)
        .param("tenantId", tenantId)
        .param("trialId", trial.trialId())
        .param("agentId", trial.agentId())
        .param("version", trial.version())
        .param("name", trial.name())
        .param("startedBy", trial.startedBy())
        .update();
  }

  public void saveCase(UUID tenantId, TrialCaseRow oldCase) {
    jdbc.sql(
            """
            insert into trial_case (tenant_id, trial_id, run_id, position, people_did)
            values (:tenantId, :trialId, :runId, :position, cast(:peopleDid as jsonb))
            """)
        .param("tenantId", tenantId)
        .param("trialId", oldCase.trialId())
        .param("runId", oldCase.runId())
        .param("position", oldCase.position())
        .param("peopleDid", SpecJson.write(oldCase.peopleDid()))
        .update();
  }

  public List<TrialRow> findAll(UUID tenantId, UUID agentId, int limit) {
    return jdbc.sql(
            """
            select * from trial
            where tenant_id = :tenantId and agent_id = :agentId
            order by created_at desc
            limit :limit
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .param("limit", limit)
        .query(TrialRepository::toTrial)
        .list();
  }

  public Optional<TrialRow> find(UUID tenantId, UUID trialId) {
    return jdbc.sql("select * from trial where tenant_id = :tenantId and trial_id = :trialId")
        .param("tenantId", tenantId)
        .param("trialId", trialId)
        .query(TrialRepository::toTrial)
        .optional();
  }

  public List<TrialCaseRow> findCases(UUID tenantId, UUID trialId) {
    return jdbc.sql(
            """
            select * from trial_case
            where tenant_id = :tenantId and trial_id = :trialId
            order by position
            """)
        .param("tenantId", tenantId)
        .param("trialId", trialId)
        .query(TrialRepository::toCase)
        .list();
  }

  public Optional<TrialCaseRow> findCase(UUID tenantId, UUID runId) {
    return jdbc.sql("select * from trial_case where tenant_id = :tenantId and run_id = :runId")
        .param("tenantId", tenantId)
        .param("runId", runId)
        .query(TrialRepository::toCase)
        .optional();
  }

  /** The judge never changes what a person has said. */
  public void saveVerdictOfJudge(UUID tenantId, UUID runId, Verdict verdict, String reason) {
    jdbc.sql(
            """
            update trial_case set verdict = :verdict, reason = :reason
            where tenant_id = :tenantId and run_id = :runId and decided_by is null
            """)
        .param("verdict", verdict.name())
        .param("reason", reason)
        .param("tenantId", tenantId)
        .param("runId", runId)
        .update();
  }

  public void saveVerdictOfPerson(UUID tenantId, UUID runId, Verdict verdict, String person) {
    jdbc.sql(
            """
            update trial_case set verdict = :verdict, decided_by = :person
            where tenant_id = :tenantId and run_id = :runId
            """)
        .param("verdict", verdict.name())
        .param("person", person)
        .param("tenantId", tenantId)
        .param("runId", runId)
        .update();
  }

  private static TrialRow toTrial(ResultSet row, int number) throws SQLException {
    return new TrialRow(
        row.getObject("trial_id", UUID.class),
        row.getObject("agent_id", UUID.class),
        row.getInt("version"),
        row.getString("name"),
        row.getString("started_by"),
        row.getTimestamp("created_at").toInstant());
  }

  private static TrialCaseRow toCase(ResultSet row, int number) throws SQLException {
    String verdict = row.getString("verdict");
    return new TrialCaseRow(
        row.getObject("trial_id", UUID.class),
        row.getObject("run_id", UUID.class),
        row.getInt("position"),
        SpecJson.read(row.getString("people_did"), ContentRef.class),
        verdict == null ? null : Verdict.valueOf(verdict),
        row.getString("reason"),
        row.getString("decided_by"));
  }
}
