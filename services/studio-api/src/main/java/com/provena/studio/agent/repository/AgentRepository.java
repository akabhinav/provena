package com.provena.studio.agent.repository;

import com.provena.spec.SpecJson;
import com.provena.studio.agent.model.Agent;
import com.provena.studio.agent.model.SaveDraft;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores agents and their drafts. */
@Repository
public class AgentRepository {

  private final JdbcClient jdbc;

  public AgentRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public void add(UUID tenantId, Agent agent) {
    jdbc.sql(
            """
            insert into agent (tenant_id, agent_id, short_name, draft, created_by)
            values (:tenantId, :agentId, :shortName, cast(:draft as jsonb), :createdBy)
            """)
        .param("tenantId", tenantId)
        .param("agentId", agent.agentId())
        .param("shortName", agent.shortName())
        .param("draft", agent.draft().toString())
        .param("createdBy", agent.createdBy())
        .update();
  }

  /** Returns false if somebody else saved in between. */
  public boolean saveDraft(UUID tenantId, UUID agentId, SaveDraft save) {
    return jdbc.sql(
                """
                update agent
                set draft = cast(:draft as jsonb), revision = revision + 1, updated_at = now(),
                    short_name = :shortName
                where tenant_id = :tenantId and agent_id = :agentId and revision = :revision
                """)
            .param("draft", save.spec().toString())
            .param("shortName", save.spec().path("id").asString())
            .param("tenantId", tenantId)
            .param("agentId", agentId)
            .param("revision", save.revision())
            .update()
        == 1;
  }

  public Optional<Agent> find(UUID tenantId, UUID agentId) {
    return jdbc.sql("select * from agent where tenant_id = :tenantId and agent_id = :agentId")
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .query(AgentRepository::toAgent)
        .optional();
  }

  public List<Agent> findAll(UUID tenantId) {
    return jdbc.sql("select * from agent where tenant_id = :tenantId order by updated_at desc")
        .param("tenantId", tenantId)
        .query(AgentRepository::toAgent)
        .list();
  }

  public boolean hasShortName(UUID tenantId, String shortName) {
    return jdbc.sql(
                "select count(*) from agent where tenant_id = :tenantId and short_name = :shortName")
            .param("tenantId", tenantId)
            .param("shortName", shortName)
            .query(Integer.class)
            .single()
        > 0;
  }

  private static Agent toAgent(ResultSet row, int number) throws SQLException {
    return new Agent(
        row.getObject("agent_id", UUID.class),
        row.getString("short_name"),
        SpecJson.MAPPER.readTree(row.getString("draft")),
        row.getInt("revision"),
        row.getString("created_by"),
        row.getTimestamp("updated_at").toInstant());
  }
}
