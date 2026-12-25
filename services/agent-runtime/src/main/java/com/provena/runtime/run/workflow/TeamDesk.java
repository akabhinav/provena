package com.provena.runtime.run.workflow;

import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.TeamAsk;
import com.provena.runtime.run.model.TeamPlan;
import com.provena.runtime.run.model.ToolStep;
import io.temporal.failure.ApplicationFailure;
import io.temporal.workflow.Async;
import io.temporal.workflow.ChildWorkflowOptions;
import io.temporal.workflow.Promise;
import io.temporal.workflow.SignalExternalWorkflowException;
import io.temporal.workflow.Workflow;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/** Hands work to team members. Each one is a run of its own, with its own steps and limits. */
final class TeamDesk {

  private static final Logger LOG = Workflow.getLogger(TeamDesk.class);

  private final RunActivities records;
  private final Map<UUID, AgentRunWorkflow> members = new LinkedHashMap<>();
  private @Nullable String stopReason;

  TeamDesk(RunActivities records) {
    this.records = records;
  }

  ToolStep delegate(TeamAsk ask) {
    TeamPlan team = records.prepareTeamRun(ask);
    if (team.plan() == null) {
      return records.saveRefusal(ask.ask(), team.refusal());
    }
    AgentRunWorkflow member =
        Workflow.newChildWorkflowStub(
            AgentRunWorkflow.class,
            ChildWorkflowOptions.newBuilder()
                .setWorkflowId(team.plan().runId().toString())
                .setTaskQueue(Queues.RUNS)
                .build());
    members.put(team.plan().runId(), member);
    Promise<RunResult> work = Async.function(member::run, team.plan());
    if (stopReason != null && isNewEnoughToStopLateMembers()) {
      // The stop came while this member was being prepared, so it was not on the list yet.
      stopEach(List.of(member), stopReason);
    }
    RunResult result = work.get();
    members.remove(team.plan().runId());
    return records.saveTeamAnswer(ask.ask(), result);
  }

  void stopAll(String reason) {
    stopReason = reason;
    stopEach(List.copyOf(members.values()), reason);
  }

  /** A run that an older release started did not send this message, and must go on as it began. */
  private static boolean isNewEnoughToStopLateMembers() {
    return Workflow.getVersion("stop-late-members", Workflow.DEFAULT_VERSION, 1) == 1;
  }

  /**
   * A member may end at this very moment. Then it needs no stop, and the others still get theirs.
   */
  static void stopEach(List<AgentRunWorkflow> members, String reason) {
    for (AgentRunWorkflow member : members) {
      try {
        member.stop(reason);
      } catch (ApplicationFailure | SignalExternalWorkflowException alreadyEnded) {
        LOG.info("A member had ended before it could be stopped");
      }
    }
  }
}
