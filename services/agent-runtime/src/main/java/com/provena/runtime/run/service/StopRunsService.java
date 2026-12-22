package com.provena.runtime.run.service;

import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.security.Caller;
import com.provena.platform.tenant.TenantSession;
import com.provena.release.service.AgentDeployed;
import com.provena.runtime.run.client.RunWorkflows;
import com.provena.runtime.run.model.QueuedRun;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunStatus;
import com.provena.runtime.run.repository.RunQueueRepository;
import com.provena.runtime.run.repository.RunRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;

/** Stops runs: one by one for a person, or all at once when an agent is paused. */
@Service
public class StopRunsService {

  private final ReadRunsService readRunsService;
  private final RunRepository runRepository;
  private final RunQueueRepository runQueueRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;
  private final RunWorkflows runWorkflows;

  public StopRunsService(
      ReadRunsService readRunsService,
      RunRepository runRepository,
      RunQueueRepository runQueueRepository,
      AuditRepository auditRepository,
      TenantSession tenantSession,
      RunWorkflows runWorkflows) {
    this.readRunsService = readRunsService;
    this.runRepository = runRepository;
    this.runQueueRepository = runQueueRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
    this.runWorkflows = runWorkflows;
  }

  public void stop(Caller caller, UUID runId) {
    readRunsService.requireVisible(caller, runId);
    stopOne(caller.tenantId(), runId, caller.name() + " stopped this run");
    tenantSession.inTransaction(
        caller.tenantId(),
        () -> auditRepository.add(caller, "run.stop", runId.toString(), Map.of()));
  }

  /** Runs only after the pause is saved, so no new run can slip in between. */
  @TransactionalEventListener
  public void stopWhenPaused(AgentDeployed event) {
    if (event.deployment().isPaused()) {
      List<QueuedRun> runs =
          runQueueRepository.findAllOf(event.tenantId(), event.deployment().agentId());
      runs.forEach(run -> stopOne(run.tenantId(), run.runId(), "The agent was paused"));
    }
  }

  private void stopOne(UUID tenantId, UUID runId, String reason) {
    RunResult stopped = new RunResult(runId, RunStatus.STOPPED, null, reason, 0, BigDecimal.ZERO);
    boolean hadNotStarted =
        tenantSession.inTransaction(
            tenantId,
            () -> {
              boolean isQueued =
                  runRepository
                      .find(tenantId, runId)
                      .map(run -> run.status() == RunStatus.QUEUED)
                      .orElse(false);
              if (isQueued) {
                runRepository.finish(tenantId, stopped);
              }
              return isQueued;
            });
    // Even a queued run may reach Temporal at this very moment, so the message is always sent.
    runWorkflows.stop(runId, reason);
    if (hadNotStarted) {
      runQueueRepository.remove(runId);
    }
  }
}
