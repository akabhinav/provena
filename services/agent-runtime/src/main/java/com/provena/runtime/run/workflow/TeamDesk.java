package com.provena.runtime.run.workflow;

import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.TeamAsk;
import com.provena.runtime.run.model.TeamPlan;
import com.provena.runtime.run.model.ToolStep;
import io.temporal.workflow.ChildWorkflowOptions;
import io.temporal.workflow.Workflow;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Hands work to team members. Each one is a run of its own, with its own steps and limits. */
final class TeamDesk {

  private final RunActivities records;
  private final Map<UUID, AgentRunWorkflow> members = new LinkedHashMap<>();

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
    RunResult result = member.run(team.plan());
    members.remove(team.plan().runId());
    return records.saveTeamAnswer(ask.ask(), result);
  }

  void stopAll(String reason) {
    List.copyOf(members.values()).forEach(member -> member.stop(reason));
  }
}
