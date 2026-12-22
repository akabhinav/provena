package com.provena.runtime.watch.service;

import com.provena.release.service.AgentDeployed;
import com.provena.runtime.watch.client.WatchSchedules;
import com.provena.spec.Watch;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

/** Follows releases: a live watcher has a schedule, any other agent has none. */
@Service
public class ScheduleWatchService {

  private final WatchSchedules watchSchedules;

  public ScheduleWatchService(WatchSchedules watchSchedules) {
    this.watchSchedules = watchSchedules;
  }

  /** If Temporal is down, this fails, and the studio sends the release again. */
  @EventListener
  public void follow(AgentDeployed event) {
    UUID agentId = event.deployment().agentId();
    Watch watch = event.bundle().spec().watch();
    if (watch == null || event.deployment().isPaused()) {
      watchSchedules.remove(agentId);
    } else {
      watchSchedules.put(event.tenantId(), agentId, watch.schedule());
    }
  }
}
