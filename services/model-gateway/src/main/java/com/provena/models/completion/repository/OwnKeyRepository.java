package com.provena.models.completion.repository;

import com.provena.models.completion.model.LockedKey;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Keeps the locked keys that customers bring for model providers. */
@Repository
public class OwnKeyRepository {

  private final JdbcClient jdbc;

  public OwnKeyRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public List<LockedKey> findAll(UUID tenantId) {
    return jdbc.sql(
            """
            select provider, locked_key as locked, ending, added_at
            from own_key where tenant_id = :tenantId
            """)
        .param("tenantId", tenantId)
        .query((row, number) ->
            new LockedKey(
                row.getString("provider"),
                row.getBytes("locked"),
                row.getString("ending"),
                row.getTimestamp("added_at").toInstant()))
        .list();
  }

  public void save(UUID tenantId, LockedKey key) {
    jdbc.sql(
            """
            insert into own_key (tenant_id, provider, locked_key, ending)
            values (:tenantId, :provider, :locked, :ending)
            on conflict (tenant_id, provider) do update
            set locked_key = excluded.locked_key, ending = excluded.ending, added_at = now()
            """)
        .param("tenantId", tenantId)
        .param("provider", key.provider())
        .param("locked", key.locked())
        .param("ending", key.ending())
        .update();
  }

  public void delete(UUID tenantId, String provider) {
    jdbc.sql("delete from own_key where tenant_id = :tenantId and provider = :provider")
        .param("tenantId", tenantId)
        .param("provider", provider)
        .update();
  }
}
