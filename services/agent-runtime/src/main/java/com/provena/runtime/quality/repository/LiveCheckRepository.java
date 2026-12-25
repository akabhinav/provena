package com.provena.runtime.quality.repository;

import com.provena.runtime.quality.model.LiveCheck;
import java.sql.Types;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores how often the judge looks at real runs. */
@Repository
public class LiveCheckRepository {

  private final JdbcClient jdbc;

  public LiveCheckRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public LiveCheck find(UUID tenantId, UUID agentId) {
    return jdbc.sql(
            """
            select share, alert_below from live_check
            where tenant_id = :tenantId and agent_id = :agentId
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .query((row, number) ->
            new LiveCheck(row.getInt("share"), row.getObject("alert_below", Double.class)))
        .optional()
        .orElse(LiveCheck.OFF);
  }

  public void save(UUID tenantId, UUID agentId, LiveCheck check, String changedBy) {
    jdbc.sql(
            """
            insert into live_check (tenant_id, agent_id, share, alert_below, changed_by)
            values (:tenantId, :agentId, :share, :alertBelow, :changedBy)
            on conflict (tenant_id, agent_id) do update
            set share = excluded.share, alert_below = excluded.alert_below,
                changed_by = excluded.changed_by, changed_at = now()
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .param("share", check.share())
        .param("alertBelow", check.alertBelow(), Types.DOUBLE)
        .param("changedBy", changedBy)
        .update();
  }
}
