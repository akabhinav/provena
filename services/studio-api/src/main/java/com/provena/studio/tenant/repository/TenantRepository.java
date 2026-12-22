package com.provena.studio.tenant.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores what we know about each company. */
@Repository
public class TenantRepository {

  private final JdbcClient jdbc;

  public TenantRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public Optional<String> findName(UUID tenantId) {
    return jdbc.sql("select name from tenant where tenant_id = :tenantId")
        .param("tenantId", tenantId)
        .query(String.class)
        .optional();
  }

  public void save(UUID tenantId, String name) {
    jdbc.sql(
            """
            insert into tenant (tenant_id, name) values (:tenantId, :name)
            on conflict (tenant_id) do update set name = excluded.name
            """)
        .param("tenantId", tenantId)
        .param("name", name)
        .update();
  }
}
