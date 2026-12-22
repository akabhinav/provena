package com.provena.runtime.watch.workflow;

import io.temporal.activity.ActivityInterface;
import java.util.UUID;

/** Starts the run of a watcher. */
@ActivityInterface
public interface WatchActivities {
  void startWatch(UUID tenantId, UUID agentId, String eventKey);
}
