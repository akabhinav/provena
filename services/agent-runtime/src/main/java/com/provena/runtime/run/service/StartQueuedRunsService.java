package com.provena.runtime.run.service;

import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.run.client.RunWorkflows;
import com.provena.runtime.run.model.QueuedRun;
import com.provena.runtime.run.model.RunBudget;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunRow;
import com.provena.runtime.run.repository.RunQueueRepository;
import com.provena.runtime.run.repository.RunRepository;
import com.provena.spec.AgentSpec;
import com.provena.spec.RunMode;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Moves waiting runs to Temporal. After a crash it carries on, because the queue is in the
 * database.
 */
@Service
public class StartQueuedRunsService {

  private static final Logger log = LoggerFactory.getLogger(StartQueuedRunsService.class);
  private static final int RUNS_AT_ONCE = 200;

  private final RunQueueRepository runQueueRepository;
  private final RunRepository runRepository;
  private final FindAgentService findAgentService;
  private final RunContentService contentService;
  private final RunWorkflows runWorkflows;
  private final TenantSession tenantSession;
  private final int activePerTenant;

  public StartQueuedRunsService(
      RunQueueRepository runQueueRepository,
      RunRepository runRepository,
      FindAgentService findAgentService,
      RunContentService contentService,
      RunWorkflows runWorkflows,
      TenantSession tenantSession,
      @Value("${provena.runs.active-per-tenant}") int activePerTenant) {
    this.runQueueRepository = runQueueRepository;
    this.runRepository = runRepository;
    this.findAgentService = findAgentService;
    this.contentService = contentService;
    this.runWorkflows = runWorkflows;
    this.tenantSession = tenantSession;
    this.activePerTenant = activePerTenant;
  }

  @Scheduled(fixedDelay = 200)
  public void startNext() {
    for (QueuedRun queued : runQueueRepository.findNext(activePerTenant, RUNS_AT_ONCE)) {
      try {
        start(queued);
      } catch (RuntimeException failure) {
        // One bad run must not hold up the queue. It is tried again in the next round.
        log.warn("Run {} could not be started yet", queued.runId(), failure);
      }
    }
  }

  private void start(QueuedRun queued) {
    Optional<RunRow> run =
        tenantSession.inTransaction(
            queued.tenantId(), () -> runRepository.find(queued.tenantId(), queued.runId()));
    if (run.isEmpty() || run.get().status().isOver()) {
      runQueueRepository.remove(queued.runId());
      return;
    }
    runWorkflows.start(planFor(run.get()));
    runQueueRepository.markStarted(queued.runId());
  }

  private RunPlan planFor(RunRow run) {
    UUID tenantId = run.startedBy().tenantId();
    AgentSpec spec = findAgentService.bundle(tenantId, run.agentId(), run.version()).spec();
    return new RunPlan(
        run.startedBy(),
        run.runId(),
        run.agentId(),
        run.version(),
        run.mode(),
        run.isForUser(),
        run.input(),
        RunBudget.from(spec.limits()),
        run.conversationId(),
        run.replyTo(),
        null,
        run.mode() == RunMode.TEST ? tryingOut(tenantId, run) : null,
        null);
  }

  /** The runs of an evaluation do not wait here, so this is a person who tries a draft. */
  private RunPlan.Rehearsal tryingOut(UUID tenantId, RunRow run) {
    return RunPlan.Rehearsal.tryingOut(
        contentService.saveToolAnswers(tenantId, run.runId(), Map.of()));
  }
}
