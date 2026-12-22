package com.provena.runtime.approval.service;

import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.approval.model.PersonDecision;
import com.provena.runtime.approval.model.WaitingDecision;
import com.provena.runtime.approval.repository.ApprovalRepository;
import com.provena.runtime.approval.repository.DecisionOutboxRepository;
import com.provena.runtime.run.client.RunWorkflows;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Tells waiting runs what people decided. A decision stays in the outbox until its run knows it.
 */
@Service
public class SendDecisionsService {

  private static final Logger log = LoggerFactory.getLogger(SendDecisionsService.class);

  private final DecisionOutboxRepository decisionOutboxRepository;
  private final ApprovalRepository approvalRepository;
  private final RunWorkflows runWorkflows;
  private final TenantSession tenantSession;

  public SendDecisionsService(
      DecisionOutboxRepository decisionOutboxRepository,
      ApprovalRepository approvalRepository,
      RunWorkflows runWorkflows,
      TenantSession tenantSession) {
    this.decisionOutboxRepository = decisionOutboxRepository;
    this.approvalRepository = approvalRepository;
    this.runWorkflows = runWorkflows;
    this.tenantSession = tenantSession;
  }

  @Scheduled(fixedDelay = 300)
  public void sendNext() {
    for (WaitingDecision waiting : decisionOutboxRepository.findNext(100)) {
      try {
        send(waiting);
      } catch (RuntimeException failure) {
        log.warn("The decision {} could not be sent yet", waiting.approvalId(), failure);
      }
    }
  }

  private void send(WaitingDecision waiting) {
    tenantSession
        .inTransaction(
            waiting.tenantId(),
            () -> approvalRepository.find(waiting.tenantId(), waiting.approvalId()))
        .ifPresent(card ->
            runWorkflows.decide(
                waiting.runId(),
                new PersonDecision(
                    card.approvalId(), card.verdict(), card.editedArguments(), card.comment())));
    decisionOutboxRepository.remove(waiting.approvalId());
  }
}
