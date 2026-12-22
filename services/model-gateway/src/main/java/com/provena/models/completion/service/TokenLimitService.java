package com.provena.models.completion.service;

import com.provena.models.completion.model.ModelSettings;
import com.provena.models.completion.model.ModelSettings.TokenLimits;
import com.provena.models.completion.repository.TokenLimitRepository;
import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads and changes how many tokens a tenant may use. */
@Service
public class TokenLimitService {

  private final TokenLimitRepository tokenLimitRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;
  private final ModelSettings settings;

  public TokenLimitService(
      TokenLimitRepository tokenLimitRepository,
      AuditRepository auditRepository,
      TenantSession tenantSession,
      ModelSettings settings) {
    this.tokenLimitRepository = tokenLimitRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
    this.settings = settings;
  }

  public TokenLimits limitsOf(UUID tenantId) {
    return tenantSession
        .inTransaction(tenantId, () -> tokenLimitRepository.find(tenantId))
        .orElse(settings.standardLimits());
  }

  @Transactional
  public void change(Caller caller, TokenLimits limits) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    tenantSession.open(caller.tenantId());
    tokenLimitRepository.save(caller.tenantId(), limits);
    auditRepository.add(caller, "token_limits.change", "tenant", Map.of("limits", limits));
  }
}
