package com.provena.studio.tenant.service;

import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.studio.tenant.model.Me;
import com.provena.studio.tenant.repository.TenantRepository;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Knows the company of the person who is signed in. */
@Service
public class CompanyService {

  private final TenantRepository tenantRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;

  public CompanyService(
      TenantRepository tenantRepository,
      AuditRepository auditRepository,
      TenantSession tenantSession) {
    this.tenantRepository = tenantRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
  }

  @Transactional(readOnly = true)
  public Me read(Caller caller) {
    tenantSession.open(caller.tenantId());
    String company = tenantRepository.findName(caller.tenantId()).orElse("Your company");
    return new Me(caller.userId(), caller.name(), company, caller.roles());
  }

  @Transactional
  public void rename(Caller caller, String name) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    tenantSession.open(caller.tenantId());
    tenantRepository.save(caller.tenantId(), name);
    auditRepository.add(
        caller, "company.rename", caller.tenantId().toString(), Map.of("name", name));
  }
}
