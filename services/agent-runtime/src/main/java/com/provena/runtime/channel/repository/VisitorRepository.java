package com.provena.runtime.channel.repository;

import com.provena.runtime.channel.model.VisitorCounts;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Counts the runs that visitors of websites started. */
@Repository
public class VisitorRepository {

  private final JdbcClient jdbc;

  public VisitorRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public VisitorCounts count(UUID tenantId, UUID agentId, String visitor) {
    return jdbc.sql(
            """
            select count(*) filter (where started_by ->> 'userId' = :visitor
                                      and created_at > now() - interval '1 minute')
                     as of_visitor_in_minute,
                   count(*) as of_all_in_day
            from run
            where tenant_id = :tenantId and agent_id = :agentId and origin = 'WEBSITE'
              and created_at > now() - interval '1 day'
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .param("visitor", visitor)
        .query(VisitorCounts.class)
        .single();
  }
}
