package com.provena.runtime.notice.repository;

import com.provena.runtime.notice.model.NoticeTarget;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores where people want to be told about decisions. */
@Repository
public class NoticeTargetRepository {

  private final JdbcClient jdbc;

  public NoticeTargetRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public void save(UUID tenantId, NoticeTarget target) {
    jdbc.sql(
            """
            insert into notice_target (tenant_id, target_id, role, kind, address)
            values (:tenantId, :targetId, :role, :kind, :address)
            """)
        .param("tenantId", tenantId)
        .param("targetId", target.targetId())
        .param("role", target.role())
        .param("kind", target.kind().name())
        .param("address", target.lockedAddress())
        .update();
  }

  public List<NoticeTarget> findAll(UUID tenantId) {
    return jdbc.sql(
            """
            select target_id, role, kind, address
            from notice_target
            where tenant_id = :tenantId
            order by role
            """)
        .param("tenantId", tenantId)
        .query((row, number) ->
            new NoticeTarget(
                row.getObject("target_id", UUID.class),
                row.getString("role"),
                NoticeTarget.Kind.valueOf(row.getString("kind")),
                row.getBytes("address")))
        .list();
  }

  public void delete(UUID tenantId, UUID targetId) {
    jdbc.sql("delete from notice_target where tenant_id = :tenantId and target_id = :targetId")
        .param("tenantId", tenantId)
        .param("targetId", targetId)
        .update();
  }
}
