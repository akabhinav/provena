package com.provena.runtime.privacy.repository;

import com.provena.runtime.privacy.model.Erasure;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Remembers whose data was erased, as a proof. */
@Repository
public class ErasureRepository {

  private final JdbcClient jdbc;

  public ErasureRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public void add(UUID tenantId, String userId, String requestedBy) {
    jdbc.sql(
            """
            insert into erasure (tenant_id, erasure_id, user_id, requested_by)
            values (:tenantId, :erasureId, :userId, :requestedBy)
            """)
        .param("tenantId", tenantId)
        .param("erasureId", UUID.randomUUID())
        .param("userId", userId)
        .param("requestedBy", requestedBy)
        .update();
  }

  public List<Erasure> findAll(UUID tenantId) {
    return jdbc.sql(
            """
            select * from erasure where tenant_id = :tenantId order by requested_at desc limit 200
            """)
        .param("tenantId", tenantId)
        .query(Erasure.class)
        .list();
  }

  public List<Erasure> findOpen(int limit) {
    return jdbc.sql(
            """
            select * from erasure where finished_at is null order by requested_at limit :limit
            """)
        .param("limit", limit)
        .query(Erasure.class)
        .list();
  }

  public void countRuns(Erasure erasure, int more) {
    jdbc.sql(
            """
            update erasure set runs = runs + :more
            where tenant_id = :tenantId and erasure_id = :erasureId
            """)
        .param("more", more)
        .param("tenantId", erasure.tenantId())
        .param("erasureId", erasure.erasureId())
        .update();
  }

  public void finish(Erasure erasure) {
    jdbc.sql(
            """
            update erasure set finished_at = now()
            where tenant_id = :tenantId and erasure_id = :erasureId
            """)
        .param("tenantId", erasure.tenantId())
        .param("erasureId", erasure.erasureId())
        .update();
  }
}
