package com.provena.runtime.run.service;

import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.live.client.LiveEvents;
import com.provena.runtime.live.model.LiveEvent;
import com.provena.runtime.run.model.StepRow;
import com.provena.runtime.run.repository.StepRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Adds a step to the timeline and shows it to anybody who is watching. */
@Service
public class RecordStepService {

  private final TenantSession tenantSession;
  private final StepRepository stepRepository;
  private final LiveEvents liveEvents;

  public RecordStepService(
      TenantSession tenantSession, StepRepository stepRepository, LiveEvents liveEvents) {
    this.tenantSession = tenantSession;
    this.stepRepository = stepRepository;
    this.liveEvents = liveEvents;
  }

  public void record(UUID tenantId, StepRow step) {
    tenantSession.inTransaction(tenantId, () -> stepRepository.save(tenantId, step));
    LiveEvent event =
        new LiveEvent(LiveEvent.Type.STEP, step.key(), step.title(), step.status(), null);
    liveEvents.publish(step.runId(), event);
  }
}
