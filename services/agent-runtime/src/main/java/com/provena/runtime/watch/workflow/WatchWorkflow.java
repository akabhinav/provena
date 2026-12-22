package com.provena.runtime.watch.workflow;

import io.temporal.workflow.WorkflowInterface;
import io.temporal.workflow.WorkflowMethod;
import java.util.UUID;

/** Wakes a watcher at its time. It only starts a normal run. */
@WorkflowInterface
public interface WatchWorkflow {
  @WorkflowMethod
  void wakeUp(UUID tenantId, UUID agentId);
}
