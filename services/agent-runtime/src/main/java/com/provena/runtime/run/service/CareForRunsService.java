package com.provena.runtime.run.service;

import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.run.client.RunWorkflows;
import com.provena.runtime.run.model.QueuedRun;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunStatus;
import com.provena.runtime.run.repository.RunQueueRepository;
import com.provena.runtime.run.repository.RunRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Keeps the tables in order: new months, and runs that Temporal no longer knows. */
@Service
public class CareForRunsService {

  private static final Duration OLD_ENOUGH = Duration.ofMinutes(10);

  private final RunRepository runRepository;
  private final RunQueueRepository runQueueRepository;
  private final RunWorkflows runWorkflows;
  private final TenantSession tenantSession;

  public CareForRunsService(
      RunRepository runRepository,
      RunQueueRepository runQueueRepository,
      RunWorkflows runWorkflows,
      TenantSession tenantSession) {
    this.runRepository = runRepository;
    this.runQueueRepository = runQueueRepository;
    this.runWorkflows = runWorkflows;
    this.tenantSession = tenantSession;
  }

  @Scheduled(initialDelay = 1, fixedDelay = 12, timeUnit = TimeUnit.HOURS)
  public void prepareNextMonths() {
    runRepository.ensurePartitions();
  }

  @Scheduled(initialDelay = 5, fixedDelay = 5, timeUnit = TimeUnit.MINUTES)
  public void closeLostRuns() {
    for (QueuedRun run : runQueueRepository.findActiveSince(Instant.now().minus(OLD_ENOUGH), 200)) {
      if (runWorkflows.isGone(run.runId())) {
        close(run);
      }
    }
  }

  private void close(QueuedRun run) {
    RunResult lost =
        new RunResult(
            run.runId(),
            RunStatus.FAILED,
            null,
            "This run was ended from outside",
            0,
            BigDecimal.ZERO);
    tenantSession.inTransaction(
        run.tenantId(),
        () -> {
          runRepository.finish(run.tenantId(), lost);
          runQueueRepository.remove(run.runId());
        });
  }
}
