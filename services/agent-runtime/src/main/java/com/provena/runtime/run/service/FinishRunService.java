package com.provena.runtime.run.service;

import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.live.client.LiveEvents;
import com.provena.runtime.live.model.LiveEvent;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.repository.RunQueueRepository;
import com.provena.runtime.run.repository.RunRepository;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;

/** Saves how a run ended. */
@Service
public class FinishRunService {

  private final RunRepository runRepository;
  private final RunQueueRepository runQueueRepository;
  private final TenantSession tenantSession;
  private final LiveEvents liveEvents;
  private final RunContentService contentService;
  private final MeterRegistry meters;

  public FinishRunService(
      RunRepository runRepository,
      RunQueueRepository runQueueRepository,
      TenantSession tenantSession,
      LiveEvents liveEvents,
      RunContentService contentService,
      MeterRegistry meters) {
    this.runRepository = runRepository;
    this.runQueueRepository = runQueueRepository;
    this.tenantSession = tenantSession;
    this.liveEvents = liveEvents;
    this.contentService = contentService;
    this.meters = meters;
  }

  public void finish(RunPlan plan, RunResult result) {
    tenantSession.inTransaction(
        plan.tenantId(),
        () -> {
          runRepository.finish(plan.tenantId(), result);
          runQueueRepository.remove(plan.runId());
        });
    String answer =
        result.answer() == null
            ? result.reason()
            : contentService.load(plan.tenantId(), result.answer());
    liveEvents.publish(
        plan.runId(),
        new LiveEvent(LiveEvent.Type.STATUS, "status", "Ended", result.status().name(), answer));
    liveEvents.forgetSoon(plan.runId());
    meters
        .counter("provena.runs.ended", "status", result.status().name(), "mode", plan.mode().name())
        .increment();
  }
}
