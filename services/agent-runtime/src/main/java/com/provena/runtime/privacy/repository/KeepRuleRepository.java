package com.provena.runtime.privacy.repository;

import com.provena.runtime.privacy.model.KeepRule;
import java.sql.Types;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores how long each company keeps its runs. */
@Repository
public class KeepRuleRepository {

  private final JdbcClient jdbc;

  public KeepRuleRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public Optional<Integer> find(UUID tenantId) {
    return jdbc.sql(
            """
            select keep_days from keep_rule where tenant_id = :tenantId and keep_days is not null
            """)
        .param("tenantId", tenantId)
        .query(Integer.class)
        .optional();
  }

  public List<KeepRule> findAll() {
    return jdbc.sql("select tenant_id, keep_days from keep_rule where keep_days is not null")
        .query(KeepRule.class)
        .list();
  }

  public void save(UUID tenantId, @Nullable Integer keepDays) {
    jdbc.sql(
            """
            insert into keep_rule (tenant_id, keep_days) values (:tenantId, :keepDays)
            on conflict (tenant_id) do update
            set keep_days = excluded.keep_days, changed_at = now()
            """)
        .param("tenantId", tenantId)
        .param("keepDays", keepDays, Types.INTEGER)
        .update();
  }
}
