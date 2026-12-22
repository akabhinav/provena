package com.provena.runtime.approval.service;

import com.provena.contract.approval.ApprovalVerdict;
import com.provena.contract.tool.ToolOutcome;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.approval.model.Approval;
import com.provena.runtime.approval.model.AskPerson;
import com.provena.runtime.approval.model.Decide;
import com.provena.runtime.approval.model.PersonDecision;
import com.provena.runtime.approval.repository.ApprovalRepository;
import com.provena.runtime.live.client.LiveEvents;
import com.provena.runtime.live.model.LiveEvent;
import com.provena.runtime.notice.model.Notice;
import com.provena.runtime.notice.service.NotifyService;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunStatus;
import com.provena.runtime.run.model.ToolStep;
import com.provena.runtime.run.repository.RunRepository;
import com.provena.runtime.run.service.FindAgentService;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Puts a card in front of the right people, reminds them, and closes the card if nobody answers.
 */
@Service
public class AskPersonService {

  private static final String ESCALATION_ROLE = Roles.ADMIN;

  private final FindAgentService findAgentService;
  private final RunRepository runRepository;
  private final ApprovalRepository approvalRepository;
  private final TenantSession tenantSession;
  private final NotifyService notifyService;
  private final LiveEvents liveEvents;

  public AskPersonService(
      FindAgentService findAgentService,
      RunRepository runRepository,
      ApprovalRepository approvalRepository,
      TenantSession tenantSession,
      NotifyService notifyService,
      LiveEvents liveEvents) {
    this.findAgentService = findAgentService;
    this.runRepository = runRepository;
    this.approvalRepository = approvalRepository;
    this.tenantSession = tenantSession;
    this.notifyService = notifyService;
    this.liveEvents = liveEvents;
  }

  public UUID ask(AskPerson question) {
    RunPlan plan = question.plan();
    Approval card = cardFor(question);
    UUID approvalId =
        tenantSession.inTransaction(
            plan.tenantId(),
            () -> {
              runRepository.setStatus(plan.tenantId(), plan.runId(), RunStatus.WAITING);
              return approvalRepository.save(plan.tenantId(), card);
            });
    liveEvents.publish(
        plan.runId(),
        new LiveEvent(
            LiveEvent.Type.APPROVAL, approvalId.toString(), card.tool(), "waiting", card.reason()));
    notifyService.notifyRole(
        plan.tenantId(), card.approverRole(), noticeFor(card, "needs your decision"));
    return approvalId;
  }

  public void remind(RunPlan plan, UUID approvalId, boolean isEscalation) {
    Approval card = require(plan.tenantId(), approvalId);
    if (card.isDecided()) {
      return;
    }
    String role = isEscalation ? ESCALATION_ROLE : card.approverRole();
    notifyService.notifyRole(
        plan.tenantId(), role, noticeFor(card, "is still waiting for a decision"));
  }

  /** The wait is over. A decision that came in at the last moment still counts. */
  public PersonDecision expire(RunPlan plan, UUID approvalId) {
    UUID tenantId = plan.tenantId();
    Decide expired = new Decide(ApprovalVerdict.EXPIRED, null, null);
    tenantSession.inTransaction(
        tenantId,
        () -> approvalRepository.decide(tenantId, approvalId, expired, "service:agent-runtime"));
    Approval card = require(tenantId, approvalId);
    return new PersonDecision(approvalId, card.verdict(), card.editedArguments(), card.comment());
  }

  private Approval require(UUID tenantId, UUID approvalId) {
    return tenantSession
        .inTransaction(tenantId, () -> approvalRepository.find(tenantId, approvalId))
        .orElseThrow(() -> new NotFoundException("The approval"));
  }

  private Approval cardFor(AskPerson question) {
    RunPlan plan = question.plan();
    ToolStep step = question.step();
    boolean isCheck = step.status() == ToolOutcome.Status.NEEDS_CHECK;
    return new Approval(
        UUID.randomUUID(),
        plan.runId(),
        plan.agentId(),
        plan.version(),
        findAgentService.bundleOf(plan).spec().name(),
        question.ask().callId(),
        isCheck ? Approval.Kind.CHECK : Approval.Kind.APPROVAL,
        question.ask().tool(),
        question.ask().arguments(),
        step.action().records() == null ? Map.of() : step.action().records(),
        step.reason(),
        step.action().fingerprint(),
        step.action().approverRole(),
        plan.isForUser() ? plan.caller().userId() : "agent",
        false,
        null,
        null,
        null,
        null,
        Instant.now());
  }

  private Notice noticeFor(Approval card, String what) {
    return new Notice(
        card.agentName() + " " + what,
        card.tool() + ": " + card.reason(),
        "/approvals?card=" + card.approvalId());
  }
}
