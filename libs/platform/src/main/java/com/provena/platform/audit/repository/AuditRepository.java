package com.provena.platform.audit.repository;

import com.provena.platform.audit.AuditEvent;
import com.provena.platform.security.Caller;
import com.provena.spec.SpecJson;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Adds to the audit log. It is saved in the same transaction as the action itself. */
@Repository
public class AuditRepository {

  private final JdbcClient jdbc;

  public AuditRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public void add(Caller caller, String action, String subject, Map<String, Object> details) {
    jdbc.sql(
            """
            insert into audit_event (tenant_id, actor, action, subject, details)
            values (:tenantId, :actor, :action, :subject, cast(:details as jsonb))
            """)
        .param("tenantId", caller.tenantId())
        .param("actor", caller.userId())
        .param("action", action)
        .param("subject", subject)
        .param("details", SpecJson.write(details))
        .update();
  }

  public List<AuditEvent> findBetween(UUID tenantId, Instant from, Instant to, int limit) {
    return jdbc.sql(
            """
            select happened_at, actor, action, subject, details
            from audit_event
            where tenant_id = :tenantId and happened_at >= :from and happened_at < :to
            order by happened_at desc
            limit :limit
            """)
        .param("tenantId", tenantId)
        .param("from", Timestamp.from(from))
        .param("to", Timestamp.from(to))
        .param("limit", limit)
        .query(AuditRepository::toEvent)
        .list();
  }

  private static AuditEvent toEvent(ResultSet row, int number) throws SQLException {
    return new AuditEvent(
        row.getTimestamp("happened_at").toInstant(),
        row.getString("actor"),
        row.getString("action"),
        row.getString("subject"),
        SpecJson.readValues(row.getString("details")));
  }
}
