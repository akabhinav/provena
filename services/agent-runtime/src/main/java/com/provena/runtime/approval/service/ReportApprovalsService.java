package com.provena.runtime.approval.service;

import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.approval.model.DecidedApproval;
import com.provena.runtime.approval.repository.ApprovalRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.stereotype.Service;

/** Lists what people decided on some days, for the audit report. */
@Service
public class ReportApprovalsService {

  private static final int MOST_ROWS = 10_000;

  private final ApprovalRepository approvalRepository;
  private final TenantSession tenantSession;

  public ReportApprovalsService(
      ApprovalRepository approvalRepository, TenantSession tenantSession) {
    this.approvalRepository = approvalRepository;
    this.tenantSession = tenantSession;
  }

  public List<DecidedApproval> read(Caller caller, LocalDate from, LocalDate to) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    Instant start = from.atStartOfDay(ZoneOffset.UTC).toInstant();
    Instant end = to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
    return tenantSession.inTransaction(
        caller.tenantId(),
        () -> approvalRepository.findDecided(caller.tenantId(), start, end, MOST_ROWS));
  }
}
