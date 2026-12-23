package com.provena.runtime.memory.repository;

import com.provena.runtime.memory.model.AgentMemory;
import com.provena.runtime.memory.model.Reader;
import com.provena.spec.Memory;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores what agents remember. */
@Repository
public class MemoryRepository {

  private static final int MOST_ROWS = 500;

  private final JdbcClient jdbc;

  public MemoryRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /** A memory that is saved again after a crash is still one memory. */
  public void save(UUID tenantId, AgentMemory memory) {
    jdbc.sql(
            """
            insert into agent_memory
              (tenant_id, memory_id, agent_id, agent_name, kind, owner, is_shared, is_from_outside,
               content, run_id, confirmed_by, created_at, expires_at)
            values (:tenantId, :memoryId, :agentId, :agentName, :kind, :owner, :isShared,
                    :isFromOutside, :content, :runId, :confirmedBy, :createdAt, :expiresAt)
            on conflict do nothing
            """)
        .param("tenantId", tenantId)
        .param("memoryId", memory.memoryId())
        .param("agentId", memory.agentId())
        .param("agentName", memory.agentName())
        .param("kind", memory.kind().name())
        .param("owner", memory.owner(), Types.VARCHAR)
        .param("isShared", memory.isShared())
        .param("isFromOutside", memory.isFromOutside())
        .param("content", memory.lockedText())
        .param("runId", memory.runId(), Types.OTHER)
        .param("confirmedBy", memory.confirmedBy(), Types.VARCHAR)
        .param("createdAt", Timestamp.from(memory.createdAt()))
        .param(
            "expiresAt",
            memory.expiresAt() == null ? null : Timestamp.from(memory.expiresAt()),
            Types.TIMESTAMP)
        .update();
  }

  /** The newest memories that this reader may see. Another person's memories are never here. */
  public List<AgentMemory> findFor(Reader reader) {
    return jdbc.sql(
            """
            select * from agent_memory
            where tenant_id = :tenantId
              and (agent_id = :agentId or (is_shared and :seesShared))
              and (owner = :owner or (owner is null and :seesCompany))
              and (expires_at is null or expires_at > now())
            order by created_at desc, memory_id
            limit :most
            """)
        .param("tenantId", reader.tenantId())
        .param("agentId", reader.agentId())
        .param("seesShared", reader.seesShared())
        .param("owner", reader.owner(), Types.VARCHAR)
        .param("seesCompany", reader.seesCompany())
        .param("most", MOST_ROWS)
        .query(MemoryRepository::toMemory)
        .list();
  }

  public Optional<AgentMemory> find(UUID tenantId, UUID memoryId) {
    return jdbc.sql(
            "select * from agent_memory where tenant_id = :tenantId and memory_id = :memoryId")
        .param("tenantId", tenantId)
        .param("memoryId", memoryId)
        .query(MemoryRepository::toMemory)
        .optional();
  }

  public void confirm(UUID tenantId, UUID memoryId, String confirmedBy) {
    jdbc.sql(
            """
            update agent_memory set confirmed_by = :confirmedBy
            where tenant_id = :tenantId and memory_id = :memoryId
            """)
        .param("confirmedBy", confirmedBy)
        .param("tenantId", tenantId)
        .param("memoryId", memoryId)
        .update();
  }

  public boolean delete(UUID tenantId, UUID memoryId) {
    return jdbc.sql(
                "delete from agent_memory where tenant_id = :tenantId and memory_id = :memoryId")
            .param("tenantId", tenantId)
            .param("memoryId", memoryId)
            .update()
        == 1;
  }

  /** Makes room: what is too old goes, and of the cases only the newest ones stay. */
  public void tidyUp(UUID tenantId, UUID agentId, int mostCases) {
    jdbc.sql(
            """
            delete from agent_memory
            where tenant_id = :tenantId and agent_id = :agentId
              and (expires_at <= now() or memory_id in (
                select memory_id from agent_memory
                where tenant_id = :tenantId and agent_id = :agentId and kind = 'CASES'
                order by created_at desc offset :mostCases))
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .param("mostCases", mostCases)
        .update();
  }

  /** Counts the memories that count for the limit. Cases make room by themselves. */
  public int countKept(UUID tenantId, UUID agentId) {
    return jdbc.sql(
            """
            select count(*) from agent_memory
            where tenant_id = :tenantId and agent_id = :agentId and kind <> 'CASES'
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .query(Integer.class)
        .single();
  }

  private static AgentMemory toMemory(ResultSet row, int number) throws SQLException {
    Timestamp expiresAt = row.getTimestamp("expires_at");
    return new AgentMemory(
        row.getObject("memory_id", UUID.class),
        row.getObject("agent_id", UUID.class),
        row.getString("agent_name"),
        Memory.Kind.valueOf(row.getString("kind")),
        row.getString("owner"),
        row.getBoolean("is_shared"),
        row.getBoolean("is_from_outside"),
        row.getBytes("content"),
        row.getObject("run_id", UUID.class),
        row.getString("confirmed_by"),
        row.getTimestamp("created_at").toInstant(),
        expiresAt == null ? null : expiresAt.toInstant());
  }
}
