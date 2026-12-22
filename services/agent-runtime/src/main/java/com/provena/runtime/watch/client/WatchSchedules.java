package com.provena.runtime.watch.client;

import com.provena.runtime.run.workflow.Queues;
import com.provena.runtime.watch.workflow.WatchWorkflow;
import io.temporal.api.enums.v1.ScheduleOverlapPolicy;
import io.temporal.client.WorkflowOptions;
import io.temporal.client.schedules.Schedule;
import io.temporal.client.schedules.ScheduleActionStartWorkflow;
import io.temporal.client.schedules.ScheduleAlreadyRunningException;
import io.temporal.client.schedules.ScheduleClient;
import io.temporal.client.schedules.ScheduleException;
import io.temporal.client.schedules.ScheduleOptions;
import io.temporal.client.schedules.SchedulePolicy;
import io.temporal.client.schedules.ScheduleSpec;
import io.temporal.client.schedules.ScheduleUpdate;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Keeps one Temporal schedule for each live watcher. */
@Component
public class WatchSchedules {

  private final ScheduleClient schedules;

  public WatchSchedules(ScheduleClient schedules) {
    this.schedules = schedules;
  }

  public void put(UUID tenantId, UUID agentId, String cron) {
    Schedule schedule =
        Schedule.newBuilder()
            .setAction(
                ScheduleActionStartWorkflow.newBuilder()
                    .setWorkflowType(WatchWorkflow.class)
                    .setArguments(tenantId, agentId)
                    .setOptions(
                        WorkflowOptions.newBuilder()
                            .setWorkflowId("watch-" + agentId)
                            .setTaskQueue(Queues.RUNS)
                            .build())
                    .build())
            .setSpec(ScheduleSpec.newBuilder().setCronExpressions(List.of(cron)).build())
            .setPolicy(
                SchedulePolicy.newBuilder()
                    .setOverlap(ScheduleOverlapPolicy.SCHEDULE_OVERLAP_POLICY_SKIP)
                    .build())
            .build();
    try {
      schedules.createSchedule(idOf(agentId), schedule, ScheduleOptions.newBuilder().build());
    } catch (ScheduleAlreadyRunningException exists) {
      schedules.getHandle(idOf(agentId)).update(input -> new ScheduleUpdate(schedule));
    }
  }

  public void remove(UUID agentId) {
    try {
      schedules.getHandle(idOf(agentId)).delete();
    } catch (ScheduleException notThere) {
      // It never had a schedule, or it is already gone. Both are fine.
    }
  }

  private String idOf(UUID agentId) {
    return "watch-" + agentId;
  }
}
