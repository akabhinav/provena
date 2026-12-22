package com.provena.runtime.watch.workflow;

import com.provena.runtime.run.workflow.Queues;
import io.temporal.activity.ActivityOptions;
import io.temporal.common.RetryOptions;
import io.temporal.workflow.Workflow;
import java.time.Duration;
import java.util.UUID;

/** The schedule gives each wake-up its own workflow ID, so a repeated one starts nothing twice. */
public class WatchWorkflowImpl implements WatchWorkflow {

  private final WatchActivities activities =
      Workflow.newActivityStub(
          WatchActivities.class,
          ActivityOptions.newBuilder()
              .setTaskQueue(Queues.RUNS)
              .setStartToCloseTimeout(Duration.ofSeconds(30))
              .setRetryOptions(RetryOptions.newBuilder().setMaximumAttempts(20).build())
              .build());

  @Override
  public void wakeUp(UUID tenantId, UUID agentId) {
    activities.startWatch(tenantId, agentId, Workflow.getInfo().getWorkflowId());
  }
}
