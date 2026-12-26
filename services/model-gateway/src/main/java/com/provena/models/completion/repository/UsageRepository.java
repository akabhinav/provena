package com.provena.models.completion.repository;

import com.provena.contract.completion.Payer;
import com.provena.contract.completion.Usage;
import com.provena.models.completion.model.PaidModel;
import com.provena.platform.tenant.TenantSession;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Keeps the permanent record of tokens and cost. */
@Repository
public class UsageRepository {

  private final JdbcClient jdbc;
  private final TenantSession tenantSession;

  public UsageRepository(JdbcClient jdbc, TenantSession tenantSession) {
    this.jdbc = jdbc;
    this.tenantSession = tenantSession;
  }

  public void save(UUID tenantId, Payer payer, PaidModel model, Usage usage) {
    tenantSession.inTransaction(
        tenantId,
        () ->
            jdbc.sql(
                    """
                    insert into usage_record
                      (tenant_id, agent_id, run_id, model, provider,
                       input_tokens, output_tokens, cost, currency, own_key)
                    values (:tenantId, :agentId, :runId, :model, :provider,
                            :input, :output, :cost, :currency, :ownKey)
                    """)
                .param("tenantId", tenantId)
                .param("agentId", payer.agentId())
                .param("runId", payer.runId())
                .param("model", model.id())
                .param("provider", model.provider())
                .param("input", usage.inputTokens())
                .param("output", usage.outputTokens())
                .param("cost", usage.cost())
                .param("currency", usage.currency())
                .param("ownKey", model.ownKey())
                .update());
  }

  /** Counts today's tokens for a tenant, or for one of its agents. */
  public long tokensToday(UUID tenantId, @Nullable UUID agentId) {
    return tenantSession.inTransaction(
        tenantId,
        () ->
            jdbc.sql(
                    """
                    select coalesce(sum(input_tokens + output_tokens), 0)
                    from usage_record
                    where tenant_id = :tenantId
                      and (cast(:agentId as uuid) is null or agent_id = :agentId)
                      and used_at >= date_trunc('day', now(), 'UTC')
                    """)
                .param("tenantId", tenantId)
                .param("agentId", agentId)
                .query(Long.class)
                .single());
  }

  public void saveTestedModel(UUID tenantId, Payer payer, String model) {
    tenantSession.inTransaction(
        tenantId,
        () ->
            jdbc.sql(
                    """
                    insert into tested_model (tenant_id, agent_id, version, model)
                    values (:tenantId, :agentId, :version, :model)
                    on conflict do nothing
                    """)
                .param("tenantId", tenantId)
                .param("agentId", payer.agentId())
                .param("version", payer.version())
                .param("model", model)
                .update());
  }

  public Set<String> findTestedModels(UUID tenantId, Payer payer) {
    return tenantSession.inTransaction(
        tenantId,
        () ->
            jdbc.sql(
                    """
                    select model from tested_model
                    where tenant_id = :tenantId and agent_id = :agentId and version = :version
                    """)
                .param("tenantId", tenantId)
                .param("agentId", payer.agentId())
                .param("version", payer.version())
                .query(String.class)
                .set());
  }
}
