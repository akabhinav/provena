package com.provena.models.completion.repository;

import com.provena.models.completion.model.DailyUsage;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Adds up usage by day. */
@Repository
public class DailyUsageRepository {

  private final JdbcClient jdbc;

  public DailyUsageRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public List<DailyUsage> find(UUID tenantId, int days) {
    return jdbc.sql(
            """
            select cast(used_at at time zone 'UTC' as date) as day, model, currency,
                   count(*) as calls, sum(input_tokens + output_tokens) as tokens, sum(cost) as cost
            from usage_record
            where tenant_id = :tenantId and used_at > now() - make_interval(days => :days)
            group by 1, 2, 3
            order by 1 desc, 2
            """)
        .param("tenantId", tenantId)
        .param("days", days)
        .query((row, number) ->
            new DailyUsage(
                row.getObject("day", LocalDate.class),
                row.getString("model"),
                row.getLong("calls"),
                row.getLong("tokens"),
                row.getBigDecimal("cost"),
                row.getString("currency")))
        .list();
  }
}
