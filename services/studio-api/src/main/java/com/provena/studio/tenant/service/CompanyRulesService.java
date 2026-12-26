package com.provena.studio.tenant.service;

import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.studio.tenant.model.CompanyRules;
import com.provena.studio.tenant.repository.CompanyRulesRepository;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Keeps the rules of a company. They reach an agent with its next version, so they are tested. */
@Service
public class CompanyRulesService {

  private final CompanyRulesRepository companyRulesRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;

  public CompanyRulesService(
      CompanyRulesRepository companyRulesRepository,
      AuditRepository auditRepository,
      TenantSession tenantSession) {
    this.companyRulesRepository = companyRulesRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
  }

  public CompanyRules read(Caller caller) {
    UUID tenantId = caller.tenantId();
    return tenantSession.inTransaction(
        tenantId,
        () ->
            new CompanyRules(
                companyRulesRepository.find(tenantId).orElse(""),
                companyRulesRepository.findBehind(tenantId)));
  }

  public @Nullable String textFor(UUID tenantId) {
    return tenantSession
        .inTransaction(tenantId, () -> companyRulesRepository.find(tenantId))
        .orElse(null);
  }

  public CompanyRules save(Caller caller, String text) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    UUID tenantId = caller.tenantId();
    tenantSession.inTransaction(
        tenantId,
        () -> {
          companyRulesRepository.save(caller, text.strip());
          auditRepository.add(
              caller, "company.rules", tenantId.toString(), Map.of("letters", text.length()));
        });
    return read(caller);
  }
}
