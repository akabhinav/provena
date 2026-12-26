package com.provena.runtime.privacy.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Finds and deletes runs with everything that belongs to them. */
@Repository
public class ForgetRepository {

  /** All tables with rows about one run. The run itself goes last. */
  private static final List<String> TABLES =
      List.of(
          "run_score",
          "run_feedback",
          "run_review",
          "approval",
          "trial_case",
          "received_event",
          "run_step",
          "run");

  private final JdbcClient jdbc;

  public ForgetRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public List<UUID> findOlderThan(UUID tenantId, Instant time, int limit) {
    return jdbc.sql(
            """
            select run_id from run
            where tenant_id = :tenantId and created_at < :time
              and status in ('FINISHED', 'FAILED', 'STOPPED')
            limit :limit
            """)
        .param("tenantId", tenantId)
        .param("time", Timestamp.from(time))
        .param("limit", limit)
        .query(UUID.class)
        .list();
  }

  public List<UUID> findOfPerson(UUID tenantId, String userId, int limit) {
    return jdbc.sql(
            """
            select run_id from run
            where tenant_id = :tenantId and started_by ->> 'userId' = :userId
              and status in ('FINISHED', 'FAILED', 'STOPPED')
            limit :limit
            """)
        .param("tenantId", tenantId)
        .param("userId", userId)
        .param("limit", limit)
        .query(UUID.class)
        .list();
  }

  /** False when nothing is left, not even a run that still works. */
  public boolean hasRuns(UUID tenantId, String userId) {
    return jdbc.sql(
            """
            select exists (
              select 1 from run where tenant_id = :tenantId and started_by ->> 'userId' = :userId)
            """)
        .param("tenantId", tenantId)
        .param("userId", userId)
        .query(Boolean.class)
        .single();
  }

  public void deleteRuns(UUID tenantId, List<UUID> runIds) {
    deleteFrom("team_message", "case_run_id", tenantId, runIds);
    TABLES.forEach(table -> deleteFrom(table, "run_id", tenantId, runIds));
  }

  public void deleteMemoriesFrom(UUID tenantId, List<UUID> runIds) {
    deleteFrom("agent_memory", "run_id", tenantId, runIds);
  }

  /** What agents remember about a person, and the thumbs that this person gave. */
  public void deleteTracesOf(UUID tenantId, String userId) {
    jdbc.sql("delete from agent_memory where tenant_id = :tenantId and owner = :userId")
        .param("tenantId", tenantId)
        .param("userId", userId)
        .update();
    jdbc.sql("delete from run_feedback where tenant_id = :tenantId and user_id = :userId")
        .param("tenantId", tenantId)
        .param("userId", userId)
        .update();
  }

  private void deleteFrom(String table, String column, UUID tenantId, List<UUID> runIds) {
    jdbc.sql("delete from " + table + " where tenant_id = :tenantId and " + column + " in (:runs)")
        .param("tenantId", tenantId)
        .param("runs", runIds)
        .update();
  }
}
