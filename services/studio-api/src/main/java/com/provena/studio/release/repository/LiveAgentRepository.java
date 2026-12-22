package com.provena.studio.release.repository;

import com.provena.release.model.Deployment;
import com.provena.spec.RunMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores which version of each agent is live. This table is the truth; the run side has copies. */
@Repository
public class LiveAgentRepository {

  private final JdbcClient jdbc;

  public LiveAgentRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public void save(UUID tenantId, Deployment deployment) {
    jdbc.sql(
            """
            insert into live_agent (tenant_id, agent_id, live_version, mode, paused)
            values (:tenantId, :agentId, :version, :mode, :paused)
            on conflict (tenant_id, agent_id) do update
            set live_version = excluded.live_version, mode = excluded.mode,
                paused = excluded.paused, updated_at = now()
            """)
        .param("tenantId", tenantId)
        .param("agentId", deployment.agentId())
        .param("version", deployment.liveVersion())
        .param("mode", deployment.mode().name())
        .param("paused", deployment.isPaused())
        .update();
  }

  public Optional<Deployment> find(UUID tenantId, UUID agentId) {
    return jdbc.sql("select * from live_agent where tenant_id = :tenantId and agent_id = :agentId")
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .query(LiveAgentRepository::toDeployment)
        .optional();
  }

  public List<Deployment> findAll(UUID tenantId) {
    return jdbc.sql("select * from live_agent where tenant_id = :tenantId")
        .param("tenantId", tenantId)
        .query(LiveAgentRepository::toDeployment)
        .list();
  }

  private static Deployment toDeployment(ResultSet row, int number) throws SQLException {
    return new Deployment(
        row.getObject("agent_id", UUID.class),
        row.getInt("live_version"),
        RunMode.valueOf(row.getString("mode")),
        row.getBoolean("paused"));
  }
}
