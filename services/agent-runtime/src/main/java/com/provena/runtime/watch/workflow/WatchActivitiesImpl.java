package com.provena.runtime.watch.workflow;

import com.provena.runtime.run.workflow.ActivityFailures;
import com.provena.runtime.watch.service.StartWatchService;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Connects the watcher's workflow to its service. */
@Component
public class WatchActivitiesImpl implements WatchActivities {

  private final StartWatchService startWatchService;

  public WatchActivitiesImpl(StartWatchService startWatchService) {
    this.startWatchService = startWatchService;
  }

  @Override
  public void startWatch(UUID tenantId, UUID agentId, String eventKey) {
    ActivityFailures.translate(() -> {
      startWatchService.start(tenantId, agentId, eventKey);
      return true;
    });
  }
}
