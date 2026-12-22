package com.provena.platform.audit.service;

import com.provena.platform.audit.AuditEvent;
import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads the audit log for an admin. */
@Service
public class ReadAuditService {

  private static final int MOST_ROWS = 10_000;

  private final TenantSession tenantSession;
  private final AuditRepository auditRepository;

  public ReadAuditService(TenantSession tenantSession, AuditRepository auditRepository) {
    this.tenantSession = tenantSession;
    this.auditRepository = auditRepository;
  }

  @Transactional(readOnly = true)
  public List<AuditEvent> read(Caller caller, LocalDate from, LocalDate to) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    tenantSession.open(caller.tenantId());
    Instant start = from.atStartOfDay(ZoneOffset.UTC).toInstant();
    Instant end = to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
    return auditRepository.findBetween(caller.tenantId(), start, end, MOST_ROWS);
  }
}
