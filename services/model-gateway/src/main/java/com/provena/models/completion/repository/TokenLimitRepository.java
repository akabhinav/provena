package com.provena.models.completion.repository;

import com.provena.models.completion.model.ModelSettings.TokenLimits;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores the token limits that differ from the standard ones. */
@Repository
public class TokenLimitRepository {

  private final JdbcClient jdbc;

  public TokenLimitRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public Optional<TokenLimits> find(UUID tenantId) {
    return jdbc.sql(
            """
            select tokens_per_day, tokens_per_minute, agent_tokens_per_day
            from token_limits
            where tenant_id = :tenantId
            """)
        .param("tenantId", tenantId)
        .query((row, number) -> new TokenLimits(row.getLong(1), row.getLong(2), row.getLong(3)))
        .optional();
  }

  public void save(UUID tenantId, TokenLimits limits) {
    jdbc.sql(
            """
            insert into token_limits
              (tenant_id, tokens_per_day, tokens_per_minute, agent_tokens_per_day)
            values (:tenantId, :day, :minute, :agentDay)
            on conflict (tenant_id) do update
            set tokens_per_day = excluded.tokens_per_day,
                tokens_per_minute = excluded.tokens_per_minute,
                agent_tokens_per_day = excluded.agent_tokens_per_day
            """)
        .param("tenantId", tenantId)
        .param("day", limits.tenantTokensPerDay())
        .param("minute", limits.tenantTokensPerMinute())
        .param("agentDay", limits.agentTokensPerDay())
        .update();
  }
}
