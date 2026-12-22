package com.provena.runtime.approval.service;

import com.provena.contract.approval.UseApproval;
import com.provena.contract.approval.UsedApproval;
import com.provena.contract.run.SuggestionStats;
import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.error.ConflictException;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.approval.model.Approval;
import com.provena.runtime.approval.model.Decide;
import com.provena.runtime.approval.model.WaitingDecision;
import com.provena.runtime.approval.repository.ApprovalRepository;
import com.provena.runtime.approval.repository.DecisionOutboxRepository;
import com.provena.runtime.approval.rules.ApprovalRules;
import com.provena.runtime.run.model.RunStatus;
import com.provena.runtime.run.repository.RunRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Saves a person's decision and passes it to the run that waits for it. */
@Service
public class DecideApprovalService {

  private final ApprovalRepository approvalRepository;
  private final DecisionOutboxRepository decisionOutboxRepository;
  private final AuditRepository auditRepository;
  private final RunRepository runRepository;
  private final TenantSession tenantSession;

  public DecideApprovalService(
      ApprovalRepository approvalRepository,
      DecisionOutboxRepository decisionOutboxRepository,
      AuditRepository auditRepository,
      RunRepository runRepository,
      TenantSession tenantSession) {
    this.approvalRepository = approvalRepository;
    this.decisionOutboxRepository = decisionOutboxRepository;
    this.auditRepository = auditRepository;
    this.runRepository = runRepository;
    this.tenantSession = tenantSession;
  }

  @Transactional
  public void decide(Caller caller, UUID approvalId, Decide decision) {
    UUID tenantId = caller.tenantId();
    tenantSession.open(tenantId);
    Approval approval =
        approvalRepository
            .find(tenantId, approvalId)
            .orElseThrow(() -> new NotFoundException("The approval"));
    // The role is checked now, not when the card was made. Somebody may have changed jobs since.
    ApprovalRules.requireMayDecide(approval, caller);
    ApprovalRules.requireFits(approval, decision);
    if (!approvalRepository.decide(tenantId, approvalId, decision, caller.userId())) {
      throw new ConflictException("already_decided", "Somebody has already decided this");
    }
    runRepository.setStatus(tenantId, approval.runId(), RunStatus.RUNNING);
    decisionOutboxRepository.add(new WaitingDecision(approvalId, tenantId, approval.runId()));
    auditRepository.add(
        caller,
        "approval." + decision.verdict().name().toLowerCase(Locale.ROOT),
        approvalId.toString(),
        Map.of(
            "tool",
            approval.tool(),
            "runId",
            approval.runId(),
            "fingerprint",
            approval.fingerprint()));
  }

  @Transactional(readOnly = true)
  public List<Approval> list(Caller caller, boolean isDecided) {
    tenantSession.open(caller.tenantId());
    boolean seesAll = caller.hasRole(Roles.BUILDER) || caller.hasRole(Roles.ADMIN);
    return approvalRepository.findAll(caller.tenantId(), isDecided, 200).stream()
        .filter(card ->
            seesAll
                || caller.hasRole(card.approverRole())
                || card.requestedBy().equals(caller.userId()))
        .toList();
  }

  /** The tool gateway asks this right before it acts. It never trusts the run's own word. */
  @Transactional(readOnly = true)
  public UsedApproval use(UUID tenantId, UUID approvalId, UseApproval request) {
    tenantSession.open(tenantId);
    return approvalRepository
        .find(tenantId, approvalId)
        .filter(approval -> ApprovalRules.fits(approval, request))
        .map(approval -> new UsedApproval(approval.verdict(), approval.decidedBy()))
        .orElse(new UsedApproval(null, null));
  }

  @Transactional(readOnly = true)
  public List<SuggestionStats> countDecisions(UUID tenantId, UUID agentId, int days) {
    tenantSession.open(tenantId);
    return approvalRepository.countDecisions(
        tenantId, agentId, Instant.now().minus(Duration.ofDays(days)));
  }
}
