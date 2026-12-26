package com.provena.runtime.privacy.service;

import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.error.ConflictException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.privacy.model.Erasure;
import com.provena.runtime.privacy.model.Keeping;
import com.provena.runtime.privacy.repository.ErasureRepository;
import com.provena.runtime.privacy.repository.KeepRuleRepository;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Lets an admin decide how long data stays, and whose data goes. */
@Service
public class PrivacyService {

  private final KeepRuleRepository keepRuleRepository;
  private final ErasureRepository erasureRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;

  public PrivacyService(
      KeepRuleRepository keepRuleRepository,
      ErasureRepository erasureRepository,
      AuditRepository auditRepository,
      TenantSession tenantSession) {
    this.keepRuleRepository = keepRuleRepository;
    this.erasureRepository = erasureRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
  }

  public Keeping readKeeping(Caller caller) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    return new Keeping(keepRuleRepository.find(caller.tenantId()).orElse(null));
  }

  public Keeping saveKeeping(Caller caller, Keeping request) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    String days = request.keepDays() == null ? "forever" : request.keepDays() + " days";
    tenantSession.inTransaction(
        caller.tenantId(),
        () -> {
          keepRuleRepository.save(caller.tenantId(), request.keepDays());
          auditRepository.add(caller, "privacy.keep", "runs", Map.of("kept", days));
        });
    return request;
  }

  public List<Erasure> readErasures(Caller caller) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    return erasureRepository.findAll(caller.tenantId());
  }

  public void erase(Caller caller, String userId) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    if (caller.userId().equals(userId)) {
      throw new ConflictException("erase_self", "Another admin must erase your own data");
    }
    tenantSession.inTransaction(
        caller.tenantId(),
        () -> {
          erasureRepository.add(caller.tenantId(), userId, caller.userId());
          auditRepository.add(caller, "person.erase", userId, Map.of());
        });
  }
}
