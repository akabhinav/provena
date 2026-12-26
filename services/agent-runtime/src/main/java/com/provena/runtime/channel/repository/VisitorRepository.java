package com.provena.runtime.channel.repository;

import com.provena.runtime.channel.model.VisitorCounts;
import com.provena.runtime.run.model.RunOrigin;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Finds the runs that strangers started, on a website or in WhatsApp. */
@Repository
public class VisitorRepository {

  private final JdbcClient jdbc;

  public VisitorRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public VisitorCounts count(UUID tenantId, UUID agentId, RunOrigin origin, String visitor) {
    return jdbc.sql(
            """
            select count(*) filter (where started_by ->> 'userId' = :visitor
                                      and created_at > now() - interval '1 minute')
                     as of_visitor_in_minute,
                   count(*) as of_all_in_day
            from run
            where tenant_id = :tenantId and agent_id = :agentId and origin = :origin
              and origin in ('WEBSITE', 'WHATSAPP')
              and created_at > now() - interval '1 day'
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .param("origin", origin.name())
        .param("visitor", visitor)
        .query(VisitorCounts.class)
        .single();
  }

  /** The talk that a person had in WhatsApp in the last 24 hours. */
  public Optional<UUID> findLastTalk(UUID tenantId, UUID agentId, String visitor) {
    return jdbc.sql(
            """
            select conversation_id
            from run
            where tenant_id = :tenantId and agent_id = :agentId and origin = 'WHATSAPP'
              and created_at > now() - interval '1 day'
              and started_by ->> 'userId' = :visitor and conversation_id is not null
            order by created_at desc
            limit 1
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .param("visitor", visitor)
        .query(UUID.class)
        .optional();
  }
}
