package com.provena.runtime.approval.repository;

import com.provena.contract.approval.ApprovalVerdict;
import com.provena.contract.run.SuggestionStats;
import com.provena.runtime.approval.model.Approval;
import com.provena.runtime.approval.model.Decide;
import com.provena.runtime.approval.model.DecidedApproval;
import com.provena.spec.SpecJson;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores the cards that wait for people, and what people decided. */
@Repository
public class ApprovalRepository {

  private final JdbcClient jdbc;

  public ApprovalRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /** Returns the ID of the card. If a crash made the step run twice, it is the first card's ID. */
  public UUID save(UUID tenantId, Approval approval) {
    return jdbc.sql(
            """
            insert into approval
              (tenant_id, approval_id, run_id, agent_id, agent_version, agent_name, call_id, kind, tool,
               arguments, records, reason, fingerprint, approver_role, requested_by)
            values
              (:tenantId, :approvalId, :runId, :agentId, :version, :agentName, :callId, :kind, :tool,
               cast(:arguments as jsonb), cast(:records as jsonb), :reason, :fingerprint, :role, :requestedBy)
            on conflict (tenant_id, call_id, kind, fingerprint) do update set reason = excluded.reason
            returning approval_id
            """)
        .param("tenantId", tenantId)
        .param("approvalId", approval.approvalId())
        .param("runId", approval.runId())
        .param("agentId", approval.agentId())
        .param("version", approval.agentVersion())
        .param("agentName", approval.agentName())
        .param("callId", approval.callId())
        .param("kind", approval.kind().name())
        .param("tool", approval.tool())
        .param("arguments", SpecJson.write(approval.arguments()))
        .param("records", SpecJson.write(approval.records()))
        .param("reason", approval.reason())
        .param("fingerprint", approval.fingerprint())
        .param("role", approval.approverRole())
        .param("requestedBy", approval.requestedBy())
        .query(UUID.class)
        .single();
  }

  public Optional<Approval> find(UUID tenantId, UUID approvalId) {
    return jdbc.sql(
            "select * from approval where tenant_id = :tenantId and approval_id = :approvalId")
        .param("tenantId", tenantId)
        .param("approvalId", approvalId)
        .query(ApprovalRepository::toApproval)
        .optional();
  }

  public List<Approval> findAll(UUID tenantId, boolean isDecided, int limit) {
    return jdbc.sql(
            """
            select * from approval
            where tenant_id = :tenantId and status = :status
            order by created_at desc
            limit :limit
            """)
        .param("tenantId", tenantId)
        .param("status", isDecided ? "DECIDED" : "WAITING")
        .param("limit", limit)
        .query(ApprovalRepository::toApproval)
        .list();
  }

  public List<DecidedApproval> findDecided(UUID tenantId, Instant from, Instant to, int limit) {
    return jdbc.sql(
            """
            select * from approval
            where tenant_id = :tenantId and decided_at >= :from and decided_at < :to
            order by decided_at desc
            limit :limit
            """)
        .param("tenantId", tenantId)
        .param("from", Timestamp.from(from))
        .param("to", Timestamp.from(to))
        .param("limit", limit)
        .query((row, number) ->
            new DecidedApproval(
                toApproval(row, number), row.getTimestamp("decided_at").toInstant()))
        .list();
  }

  /** Only the first decision counts. Returns false if somebody was faster. */
  public boolean decide(UUID tenantId, UUID approvalId, Decide decision, String decidedBy) {
    return jdbc.sql(
                """
                update approval
                set status = 'DECIDED', verdict = :verdict, comment = :comment,
                    edited_arguments = cast(:edited as jsonb), decided_by = :decidedBy, decided_at = now()
                where tenant_id = :tenantId and approval_id = :approvalId and status = 'WAITING'
                """)
            .param("verdict", decision.verdict().name())
            .param("comment", decision.comment())
            .param(
                "edited",
                decision.editedArguments() == null
                    ? null
                    : SpecJson.write(decision.editedArguments()),
                Types.VARCHAR)
            .param("decidedBy", decidedBy)
            .param("tenantId", tenantId)
            .param("approvalId", approvalId)
            .update()
        == 1;
  }

  public List<SuggestionStats> countDecisions(UUID tenantId, UUID agentId, Instant from) {
    return jdbc.sql(
            """
            select tool,
                   count(*) filter (where verdict = 'APPROVED') as accepted,
                   count(*) filter (where verdict = 'EDITED') as changed,
                   count(*) filter (where verdict = 'REJECTED') as rejected
            from approval
            where tenant_id = :tenantId and agent_id = :agentId and decided_at >= :from and kind = 'APPROVAL'
            group by tool
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .param("from", Timestamp.from(from))
        .query((row, number) ->
            new SuggestionStats(
                row.getString("tool"),
                row.getInt("accepted"),
                row.getInt("changed"),
                row.getInt("rejected")))
        .list();
  }

  private static Approval toApproval(ResultSet row, int number) throws SQLException {
    String verdict = row.getString("verdict");
    String edited = row.getString("edited_arguments");
    return new Approval(
        row.getObject("approval_id", UUID.class),
        row.getObject("run_id", UUID.class),
        row.getObject("agent_id", UUID.class),
        row.getInt("agent_version"),
        row.getString("agent_name"),
        row.getString("call_id"),
        Approval.Kind.valueOf(row.getString("kind")),
        row.getString("tool"),
        SpecJson.readValues(row.getString("arguments")),
        SpecJson.readValues(row.getString("records")),
        row.getString("reason"),
        row.getString("fingerprint"),
        row.getString("approver_role"),
        row.getString("requested_by"),
        "DECIDED".equals(row.getString("status")),
        verdict == null ? null : ApprovalVerdict.valueOf(verdict),
        row.getString("comment"),
        edited == null ? null : SpecJson.readValues(edited),
        row.getString("decided_by"),
        row.getTimestamp("created_at").toInstant());
  }
}
