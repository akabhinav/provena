package com.provena.studio.pipeline.repository;

import com.provena.studio.pipeline.model.PipelineKey;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores the keys of build pipelines. */
@Repository
public class PipelineKeyRepository {

  private final JdbcClient jdbc;

  public PipelineKeyRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public void add(UUID tenantId, PipelineKey key) {
    jdbc.sql(
            """
            insert into pipeline_key (tenant_id, key_id, agent_id, name, secret_hash, created_by)
            values (:tenantId, :keyId, :agentId, :name, :secretHash, :createdBy)
            """)
        .param("tenantId", tenantId)
        .param("keyId", key.keyId())
        .param("agentId", key.agentId())
        .param("name", key.name())
        .param("secretHash", key.secretHash())
        .param("createdBy", key.createdBy())
        .update();
  }

  public Optional<PipelineKey> find(UUID tenantId, UUID keyId) {
    return jdbc.sql("select * from pipeline_key where tenant_id = :tenantId and key_id = :keyId")
        .param("tenantId", tenantId)
        .param("keyId", keyId)
        .query(PipelineKeyRepository::toKey)
        .optional();
  }

  public List<PipelineKey> findAll(UUID tenantId, UUID agentId) {
    return jdbc.sql(
            """
            select * from pipeline_key
            where tenant_id = :tenantId and agent_id = :agentId
            order by created_at
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .query(PipelineKeyRepository::toKey)
        .list();
  }

  public void markUsed(UUID tenantId, UUID keyId) {
    jdbc.sql(
            """
            update pipeline_key set last_used = now()
            where tenant_id = :tenantId and key_id = :keyId
            """)
        .param("tenantId", tenantId)
        .param("keyId", keyId)
        .update();
  }

  public boolean delete(UUID tenantId, UUID agentId, UUID keyId) {
    return jdbc.sql(
                """
                delete from pipeline_key
                where tenant_id = :tenantId and agent_id = :agentId and key_id = :keyId
                """)
            .param("tenantId", tenantId)
            .param("agentId", agentId)
            .param("keyId", keyId)
            .update()
        > 0;
  }

  private static PipelineKey toKey(ResultSet row, int number) throws SQLException {
    Timestamp lastUsed = row.getTimestamp("last_used");
    Instant usedAt = lastUsed == null ? null : lastUsed.toInstant();
    return new PipelineKey(
        row.getObject("key_id", UUID.class),
        row.getObject("agent_id", UUID.class),
        row.getString("name"),
        row.getBytes("secret_hash"),
        row.getString("created_by"),
        row.getTimestamp("created_at").toInstant(),
        usedAt);
  }
}
