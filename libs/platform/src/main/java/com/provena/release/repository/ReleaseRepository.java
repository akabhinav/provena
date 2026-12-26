package com.provena.release.repository;

import com.provena.release.model.Deployment;
import com.provena.release.model.ReleasedAgent;
import com.provena.spec.AgentBundle;
import com.provena.spec.RunMode;
import com.provena.spec.SpecJson;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Keeps this service's own copy of releases, so a studio outage never stops live agents. */
@Repository
public class ReleaseRepository {

  private final JdbcClient jdbc;

  public ReleaseRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /**
   * Saving the same version again changes nothing, except that a tested one may become live. A
   * draft that somebody tries has a number below zero. It never goes live, and its newest text
   * counts.
   */
  public void save(UUID tenantId, AgentBundle bundle, boolean isApprovedForLive) {
    jdbc.sql(
            """
            insert into released_agent
              (tenant_id, agent_id, version, agent_name, bundle, approved_for_live)
            values (:tenantId, :agentId, :version, :name, cast(:bundle as jsonb), :approved)
            on conflict (tenant_id, agent_id, version) do update
            set approved_for_live = released_agent.approved_for_live or excluded.approved_for_live,
              bundle = case when released_agent.version < 0
                then excluded.bundle else released_agent.bundle end
            """)
        .param("tenantId", tenantId)
        .param("agentId", bundle.agentId())
        .param("version", bundle.version())
        .param("name", bundle.spec().id())
        .param("bundle", SpecJson.write(bundle))
        .param("approved", isApprovedForLive)
        .update();
  }

  public Optional<ReleasedAgent> find(UUID tenantId, UUID agentId, int version) {
    return jdbc.sql(
            """
            select bundle, approved_for_live
            from released_agent
            where tenant_id = :tenantId and agent_id = :agentId and version = :version
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .param("version", version)
        .query((row, number) ->
            new ReleasedAgent(
                SpecJson.read(row.getString("bundle"), AgentBundle.class),
                row.getBoolean("approved_for_live")))
        .optional();
  }

  public void saveDeployment(UUID tenantId, Deployment deployment) {
    jdbc.sql(
            """
            insert into deployment (tenant_id, agent_id, live_version, mode, paused)
            values (:tenantId, :agentId, :version, :mode, :paused)
            on conflict (tenant_id, agent_id) do update
            set live_version = excluded.live_version, mode = excluded.mode, paused = excluded.paused
            """)
        .param("tenantId", tenantId)
        .param("agentId", deployment.agentId())
        .param("version", deployment.liveVersion())
        .param("mode", deployment.mode().name())
        .param("paused", deployment.isPaused())
        .update();
  }

  public Optional<Deployment> findDeployment(UUID tenantId, UUID agentId) {
    return jdbc.sql(
            """
            select agent_id, live_version, mode, paused
            from deployment
            where tenant_id = :tenantId and agent_id = :agentId
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .query(ReleaseRepository::toDeployment)
        .optional();
  }

  /** Finds an agent by the short name that teams use, such as invoice-checker. */
  public Optional<Deployment> findDeploymentByName(UUID tenantId, String agentName) {
    return jdbc.sql(
            """
            select d.agent_id, d.live_version, d.mode, d.paused
            from deployment d
            join released_agent r
              on r.tenant_id = d.tenant_id and r.agent_id = d.agent_id and r.version = d.live_version
            where d.tenant_id = :tenantId and r.agent_name = :agentName
            """)
        .param("tenantId", tenantId)
        .param("agentName", agentName)
        .query(ReleaseRepository::toDeployment)
        .optional();
  }

  private static Deployment toDeployment(ResultSet row, int number) throws SQLException {
    return new Deployment(
        row.getObject("agent_id", UUID.class),
        row.getInt("live_version"),
        RunMode.valueOf(row.getString("mode")),
        row.getBoolean("paused"));
  }
}
