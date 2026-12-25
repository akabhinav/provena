package com.provena.runtime.run.repository;

import com.provena.platform.security.Caller;
import com.provena.platform.storage.ContentRef;
import com.provena.runtime.run.model.ReplyTo;
import com.provena.runtime.run.model.RunFilter;
import com.provena.runtime.run.model.RunOrigin;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunRow;
import com.provena.runtime.run.model.RunStatus;
import com.provena.spec.RunMode;
import com.provena.spec.SpecJson;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores runs. */
@Repository
public class RunRepository {

  private final JdbcClient jdbc;

  public RunRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public void save(UUID tenantId, RunRow run) {
    jdbc.sql(
            """
            insert into run
              (tenant_id, run_id, agent_id, version, agent_name, mode, origin, started_by, is_for_user,
               status, title, input, conversation_id, parent_run_id, reply_to, currency)
            values
              (:tenantId, :runId, :agentId, :version, :agentName, :mode, :origin,
               cast(:startedBy as jsonb), :isForUser, :status, :title, cast(:input as jsonb),
               :conversationId, :parentRunId, cast(:replyTo as jsonb), :currency)
            """)
        .param("tenantId", tenantId)
        .param("runId", run.runId())
        .param("agentId", run.agentId())
        .param("version", run.version())
        .param("agentName", run.agentName())
        .param("mode", run.mode().name())
        .param("origin", run.origin().name())
        .param("startedBy", SpecJson.write(run.startedBy()))
        .param("isForUser", run.isForUser())
        .param("status", run.status().name())
        .param("title", run.title())
        .param("input", SpecJson.write(run.input()))
        .param("conversationId", run.conversationId(), Types.OTHER)
        .param("parentRunId", run.parentRunId(), Types.OTHER)
        .param(
            "replyTo", run.replyTo() == null ? null : SpecJson.write(run.replyTo()), Types.VARCHAR)
        .param("currency", run.currency())
        .update();
  }

  public Optional<RunRow> find(UUID tenantId, UUID runId) {
    return jdbc.sql("select * from run where tenant_id = :tenantId and run_id = :runId")
        .param("tenantId", tenantId)
        .param("runId", runId)
        .query(RunRepository::toRun)
        .optional();
  }

  public List<RunRow> findAll(UUID tenantId, RunFilter filter) {
    return jdbc.sql(
            """
            select * from run
            where tenant_id = :tenantId
              and mode not in ('TEST', 'TRIAL')
              and (cast(:agentId as uuid) is null or agent_id = cast(:agentId as uuid))
              and (cast(:status as text) is null or status = :status)
              and (cast(:conversationId as uuid) is null or conversation_id = cast(:conversationId as uuid))
              and (cast(:startedBy as text) is null or started_by ->> 'userId' = :startedBy)
              and (cast(:before as timestamptz) is null or created_at < cast(:before as timestamptz))
            order by created_at desc
            limit :limit
            """)
        .param("tenantId", tenantId)
        .param(
            "agentId", filter.agentId() == null ? null : filter.agentId().toString(), Types.VARCHAR)
        .param("status", filter.status() == null ? null : filter.status().name(), Types.VARCHAR)
        .param(
            "conversationId",
            filter.conversationId() == null ? null : filter.conversationId().toString(),
            Types.VARCHAR)
        .param("startedBy", filter.startedBy(), Types.VARCHAR)
        .param("before", filter.before() == null ? null : filter.before().toString(), Types.VARCHAR)
        .param("limit", filter.limit())
        .query(RunRepository::toRun)
        .list();
  }

  /** The finished turns of a talk, the newest first. Practice runs never mix with real ones. */
  public List<RunRow> findTurns(UUID tenantId, RunPlan plan, int limit) {
    return jdbc.sql(
            """
            select * from run
            where tenant_id = :tenantId and agent_id = :agentId and status = 'FINISHED'
              and conversation_id = :conversationId and started_by ->> 'userId' = :startedBy
              and (mode in ('TEST', 'TRIAL')) = :isPractice
            order by created_at desc
            limit :limit
            """)
        .param("tenantId", tenantId)
        .param("agentId", plan.agentId())
        .param("conversationId", plan.conversationId())
        .param("startedBy", plan.caller().userId())
        .param("isPractice", plan.isPractice())
        .param("limit", limit)
        .query(RunRepository::toRun)
        .list();
  }

  /** What was said before this run in the same talk, the oldest first. */
  public List<RunRow> findEarlierTurns(UUID tenantId, RunRow run) {
    return jdbc.sql(
            """
            select * from run
            where tenant_id = :tenantId and agent_id = :agentId
              and conversation_id = :conversationId and created_at < :before
              and started_by ->> 'userId' = :startedBy
            order by created_at
            limit 50
            """)
        .param("tenantId", tenantId)
        .param("agentId", run.agentId())
        .param("conversationId", run.conversationId())
        .param("startedBy", run.startedBy().userId())
        .param("before", Timestamp.from(run.createdAt()))
        .query(RunRepository::toRun)
        .list();
  }

  public List<RunRow> findTeamRuns(UUID tenantId, UUID parentRunId) {
    return jdbc.sql(
            """
            select * from run
            where tenant_id = :tenantId and parent_run_id = :parentRunId
            order by created_at
            """)
        .param("tenantId", tenantId)
        .param("parentRunId", parentRunId)
        .query(RunRepository::toRun)
        .list();
  }

  /** The newest finished run of an agent. A watcher compares its new findings with it. */
  public Optional<RunRow> findLastFinished(UUID tenantId, UUID agentId, RunOrigin origin) {
    return jdbc.sql(
            """
            select * from run
            where tenant_id = :tenantId and agent_id = :agentId and origin = :origin
              and status = 'FINISHED' and mode not in ('TEST', 'TRIAL')
            order by created_at desc
            limit 1
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .param("origin", origin.name())
        .query(RunRepository::toRun)
        .optional();
  }

  /** A run that is over stays as it is, whatever arrives late. */
  public void setStatus(UUID tenantId, UUID runId, RunStatus status) {
    jdbc.sql(
            """
            update run set status = :status
            where tenant_id = :tenantId and run_id = :runId and finished_at is null
            """)
        .param("status", status.name())
        .param("tenantId", tenantId)
        .param("runId", runId)
        .update();
  }

  public void finish(UUID tenantId, RunResult result) {
    jdbc.sql(
            """
            update run
            set status = :status, answer = cast(:answer as jsonb), reason = :reason,
                tokens = :tokens, cost = :cost, finished_at = now()
            where tenant_id = :tenantId and run_id = :runId and finished_at is null
            """)
        .param("status", result.status().name())
        .param(
            "answer",
            result.answer() == null ? null : SpecJson.write(result.answer()),
            Types.VARCHAR)
        .param("reason", result.reason())
        .param("tokens", result.tokens())
        .param("cost", result.cost())
        .param("tenantId", tenantId)
        .param("runId", result.runId())
        .update();
  }

  /** Makes room for the coming months. */
  public void ensurePartitions() {
    jdbc.sql("select 1 from (select ensure_partitions()) done").query(Integer.class).single();
  }

  private static RunRow toRun(ResultSet row, int number) throws SQLException {
    String answer = row.getString("answer");
    String replyTo = row.getString("reply_to");
    Timestamp finishedAt = row.getTimestamp("finished_at");
    return new RunRow(
        row.getObject("run_id", UUID.class),
        row.getTimestamp("created_at").toInstant(),
        row.getObject("agent_id", UUID.class),
        row.getInt("version"),
        row.getString("agent_name"),
        RunMode.valueOf(row.getString("mode")),
        RunOrigin.valueOf(row.getString("origin")),
        SpecJson.read(row.getString("started_by"), Caller.class),
        row.getBoolean("is_for_user"),
        RunStatus.valueOf(row.getString("status")),
        row.getString("title"),
        SpecJson.read(row.getString("input"), ContentRef.class),
        answer == null ? null : SpecJson.read(answer, ContentRef.class),
        row.getString("reason"),
        row.getObject("conversation_id", UUID.class),
        row.getObject("parent_run_id", UUID.class),
        replyTo == null ? null : SpecJson.read(replyTo, ReplyTo.class),
        row.getLong("tokens"),
        row.getBigDecimal("cost"),
        row.getString("currency"),
        finishedAt == null ? null : finishedAt.toInstant());
  }
}
