package com.provena.models.completion.repository;

import com.provena.contract.completion.MoneyLevel;
import com.provena.models.completion.model.MoneyLimit;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Keeps the limits in money, and which warning was already sent. */
@Repository
public class MoneyLimitRepository {

  private final JdbcClient jdbc;

  public MoneyLimitRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public Optional<MoneyLimit> find(UUID tenantId) {
    return jdbc.sql(
            """
            select per_month, currency, warn_at from money_limit where tenant_id = :tenantId
            """)
        .param("tenantId", tenantId)
        .query(MoneyLimit.class)
        .optional();
  }

  public List<UUID> findTenants() {
    return jdbc.sql("select tenant_id from money_limit").query(UUID.class).list();
  }

  /** A changed limit starts afresh, so its warnings come again. */
  public void save(UUID tenantId, MoneyLimit limit) {
    jdbc.sql(
            """
            insert into money_limit (tenant_id, per_month, currency, warn_at)
            values (:tenantId, :perMonth, :currency, :warnAt)
            on conflict (tenant_id) do update
            set per_month = excluded.per_month, currency = excluded.currency,
                warn_at = excluded.warn_at, told_month = null, told_level = null
            """)
        .param("tenantId", tenantId)
        .param("perMonth", limit.perMonth())
        .param("currency", limit.currency())
        .param("warnAt", limit.warnAt())
        .update();
  }

  public void delete(UUID tenantId) {
    jdbc.sql("delete from money_limit where tenant_id = :tenantId")
        .param("tenantId", tenantId)
        .update();
  }

  /** Says true once for each month and level, also when two copies of the service ask. */
  public boolean isFirstTelling(UUID tenantId, LocalDate month, MoneyLevel level) {
    return jdbc.sql(
                """
                update money_limit set told_month = :month, told_level = :level
                where tenant_id = :tenantId
                  and (told_month is distinct from :month
                       or (told_level = 'CLOSE' and :level = 'REACHED'))
                """)
            .param("tenantId", tenantId)
            .param("month", month)
            .param("level", level.name())
            .update()
        > 0;
  }

  /** What the company spent since this day, for each currency. */
  public Map<String, BigDecimal> spentSince(UUID tenantId, LocalDate day) {
    return jdbc
        .sql(
            """
            select currency, sum(cost) as cost from usage_record
            where tenant_id = :tenantId and used_at >= cast(:day as date) at time zone 'UTC'
            group by currency
            """)
        .param("tenantId", tenantId)
        .param("day", day)
        .query((row, number) -> Map.entry(row.getString("currency"), row.getBigDecimal("cost")))
        .list()
        .stream()
        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
  }
}
