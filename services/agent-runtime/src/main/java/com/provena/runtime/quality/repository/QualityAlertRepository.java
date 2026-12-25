package com.provena.runtime.quality.repository;

import com.provena.runtime.quality.model.QualityAlert;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores when an agent got worse. */
@Repository
public class QualityAlertRepository {

  private final JdbcClient jdbc;

  public QualityAlertRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /** False if this alert is already open. Then people know about it. */
  public boolean open(UUID tenantId, QualityAlert alert) {
    int added =
        jdbc.sql(
                """
                insert into quality_alert
                  (tenant_id, alert_id, agent_id, agent_name, metric, average, alert_below)
                values (:tenantId, :alertId, :agentId, :agentName, :metric, :average, :alertBelow)
                on conflict do nothing
                """)
            .param("tenantId", tenantId)
            .param("alertId", alert.alertId())
            .param("agentId", alert.agentId())
            .param("agentName", alert.agentName())
            .param("metric", alert.metric())
            .param("average", alert.average())
            .param("alertBelow", alert.alertBelow())
            .update();
    return added > 0;
  }

  /** Without a metric, all alerts of the agent end. */
  public void close(UUID tenantId, UUID agentId, @Nullable String metric) {
    jdbc.sql(
            """
            update quality_alert set ended_at = now()
            where tenant_id = :tenantId and agent_id = :agentId and ended_at is null
              and (cast(:metric as text) is null or metric = :metric)
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .param("metric", metric, Types.VARCHAR)
        .update();
  }

  public List<QualityAlert> findOpen(UUID tenantId) {
    return jdbc.sql(
            """
            select * from quality_alert
            where tenant_id = :tenantId and ended_at is null
            order by started_at desc
            """)
        .param("tenantId", tenantId)
        .query(QualityAlertRepository::toAlert)
        .list();
  }

  private static QualityAlert toAlert(ResultSet row, int number) throws SQLException {
    Timestamp ended = row.getTimestamp("ended_at");
    Instant endedAt = ended == null ? null : ended.toInstant();
    return new QualityAlert(
        row.getObject("alert_id", UUID.class),
        row.getObject("agent_id", UUID.class),
        row.getString("agent_name"),
        row.getString("metric"),
        row.getDouble("average"),
        row.getDouble("alert_below"),
        row.getTimestamp("started_at").toInstant(),
        endedAt);
  }
}
