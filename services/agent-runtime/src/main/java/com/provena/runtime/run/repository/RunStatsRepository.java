package com.provena.runtime.run.repository;

import com.provena.runtime.run.model.AgentStats;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Counts runs for the monitor. */
@Repository
public class RunStatsRepository {

  private final JdbcClient jdbc;

  public RunStatsRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /**
   * The cost of a run has the cost of its team in it. It is taken off, as the team counts itself.
   */
  public List<AgentStats> countByDay(UUID tenantId, Instant from) {
    return jdbc.sql(
            """
            select agent_id, max(agent_name) as agent_name, currency,
                   (created_at at time zone 'utc')::date as day,
                   count(*) as runs,
                   count(*) filter (where status = 'FINISHED') as finished,
                   count(*) filter (where status in ('FAILED', 'STOPPED')) as failed,
                   sum(cost - coalesce(
                     (select sum(member.cost) from run member
                      where member.tenant_id = run.tenant_id and member.parent_run_id = run.run_id), 0)) as cost,
                   coalesce(avg(extract(epoch from finished_at - created_at)), 0) as seconds
            from run
            where tenant_id = :tenantId and created_at >= :from and mode not in ('TEST', 'TRIAL')
            group by agent_id, currency, day
            order by day, agent_name
            """)
        .param("tenantId", tenantId)
        .param("from", Timestamp.from(from))
        .query(RunStatsRepository::toStats)
        .list();
  }

  private static AgentStats toStats(ResultSet row, int number) throws SQLException {
    return new AgentStats(
        row.getObject("agent_id", UUID.class),
        row.getString("agent_name"),
        row.getObject("day", LocalDate.class),
        row.getInt("runs"),
        row.getInt("finished"),
        row.getInt("failed"),
        row.getBigDecimal("cost"),
        row.getString("currency"),
        row.getDouble("seconds"));
  }
}
