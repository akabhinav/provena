package com.provena.tools.call.repository;

import com.provena.contract.tool.ToolOutcome;
import com.provena.spec.SpecJson;
import com.provena.tools.call.model.PreparedCall;
import com.provena.tools.call.model.SavedToolCall;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Remembers every write, so that no action happens twice. */
@Repository
public class ToolCallRepository {

  private final JdbcClient jdbc;

  public ToolCallRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public Optional<SavedToolCall> find(UUID tenantId, String callId) {
    return jdbc.sql(
            """
            select fingerprint, status, outcome, sent_at
            from tool_call
            where tenant_id = :tenantId and call_id = :callId
            """)
        .param("tenantId", tenantId)
        .param("callId", callId)
        .query(ToolCallRepository::toSavedCall)
        .optional();
  }

  /** Returns false if another worker has already claimed this call. */
  public boolean claim(PreparedCall call, LocalDate day) {
    return jdbc.sql(
                """
                insert into tool_call
                  (tenant_id, call_id, run_id, agent_id, tool, fingerprint, status, amount, day)
                values (:tenantId, :callId, :runId, :agentId, :tool, :fingerprint, 'SENDING', :amount, :day)
                on conflict do nothing
                """)
            .param("tenantId", call.tenantId())
            .param("callId", call.request().callId())
            .param("runId", call.request().run().runId())
            .param("agentId", call.request().run().agentId())
            .param("tool", call.tool().name())
            .param("fingerprint", call.fingerprint(Map.of()))
            .param("amount", call.amount())
            .param("day", day)
            .update()
        == 1;
  }

  /** Takes over a call whose first try is over. Only one worker can win. */
  public boolean claimAgain(UUID tenantId, String callId, Instant earlierTry) {
    return jdbc.sql(
                """
                update tool_call
                set status = 'SENDING', sent_at = now()
                where tenant_id = :tenantId and call_id = :callId
                  and status <> 'FINISHED' and sent_at = :earlierTry
                """)
            .param("tenantId", tenantId)
            .param("callId", callId)
            .param("earlierTry", Timestamp.from(earlierTry))
            .update()
        == 1;
  }

  public boolean saveOutcome(UUID tenantId, String callId, ToolOutcome outcome) {
    return jdbc.sql(
                """
                update tool_call
                set status = 'FINISHED', outcome = cast(:outcome as jsonb), finished_at = now()
                where tenant_id = :tenantId and call_id = :callId and status <> 'FINISHED'
                """)
            .param("outcome", SpecJson.write(outcome))
            .param("tenantId", tenantId)
            .param("callId", callId)
            .update()
        == 1;
  }

  public void markForPersonCheck(UUID tenantId, String callId) {
    jdbc.sql(
            """
            update tool_call
            set status = 'CHECK'
            where tenant_id = :tenantId and call_id = :callId and status = 'SENDING'
            """)
        .param("tenantId", tenantId)
        .param("callId", callId)
        .update();
  }

  public void deleteOfRuns(UUID tenantId, List<UUID> runIds) {
    jdbc.sql("delete from tool_call where tenant_id = :tenantId and run_id in (:runs)")
        .param("tenantId", tenantId)
        .param("runs", runIds)
        .update();
  }

  private static SavedToolCall toSavedCall(ResultSet row, int number) throws SQLException {
    String outcome = row.getString("outcome");
    return new SavedToolCall(
        row.getString("fingerprint"),
        SavedToolCall.Status.valueOf(row.getString("status")),
        outcome == null ? null : SpecJson.read(outcome, ToolOutcome.class),
        row.getTimestamp("sent_at").toInstant());
  }
}
