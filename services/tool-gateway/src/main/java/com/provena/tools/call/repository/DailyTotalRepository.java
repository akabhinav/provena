package com.provena.tools.call.repository;

import com.provena.tools.call.model.PreparedCall;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Counts what each agent has spent today. */
@Repository
public class DailyTotalRepository {

  private final JdbcClient jdbc;

  public DailyTotalRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /** Reserves money in one statement, so two calls can never share the last rupee. */
  public boolean reserveWithin(PreparedCall call, LocalDate day, @Nullable BigDecimal dayLimit) {
    jdbc.sql(
            """
            insert into daily_total (tenant_id, agent_id, tool, day)
            values (:tenantId, :agentId, :tool, :day)
            on conflict do nothing
            """)
        .params(keysOf(call, day))
        .update();
    return jdbc.sql(
                """
                update daily_total
                set reserved = reserved + :amount
                where tenant_id = :tenantId and agent_id = :agentId and tool = :tool and day = :day
                  and (cast(:dayLimit as numeric) is null or spent + reserved + :amount <= :dayLimit)
                """)
            .params(keysOf(call, day))
            .param("amount", call.amount())
            .param("dayLimit", dayLimit)
            .update()
        == 1;
  }

  /** Turns reserved money into spent money, or gives it back. It uses the day of the first try. */
  public void settle(UUID tenantId, String callId, boolean isSpent) {
    jdbc.sql(
            """
            update daily_total t
            set reserved = t.reserved - c.amount,
                spent = t.spent + case when :isSpent then c.amount else 0 end
            from tool_call c
            where c.tenant_id = :tenantId and c.call_id = :callId
              and t.tenant_id = c.tenant_id and t.agent_id = c.agent_id
              and t.tool = c.tool and t.day = c.day
            """)
        .param("isSpent", isSpent)
        .param("tenantId", tenantId)
        .param("callId", callId)
        .update();
  }

  private Map<String, Object> keysOf(PreparedCall call, LocalDate day) {
    return Map.of(
        "tenantId", call.tenantId(),
        "agentId", call.request().run().agentId(),
        "tool", call.tool().name(),
        "day", day);
  }
}
