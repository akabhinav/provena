package com.provena.runtime.evaluation.workflow;

import com.provena.runtime.evaluation.model.EvaluationPlan;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunStatus;
import com.provena.runtime.run.workflow.AgentRunWorkflow;
import com.provena.runtime.run.workflow.Queues;
import io.temporal.activity.ActivityOptions;
import io.temporal.common.RetryOptions;
import io.temporal.workflow.Async;
import io.temporal.workflow.ChildWorkflowOptions;
import io.temporal.workflow.Promise;
import io.temporal.workflow.Workflow;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Runs several cases at the same time. Every test run is a normal run with prepared answers. */
public class EvaluationWorkflowImpl implements EvaluationWorkflow {

  private static final int CASES_AT_ONCE = 4;

  // Test runs wait in a queue of their own, so they never slow down live runs.
  private final EvaluationActivities activities =
      Workflow.newActivityStub(
          EvaluationActivities.class,
          ActivityOptions.newBuilder()
              .setTaskQueue(Queues.TESTS)
              .setStartToCloseTimeout(Duration.ofMinutes(5))
              .setRetryOptions(RetryOptions.newBuilder().setMaximumAttempts(5).build())
              .build());

  @Override
  public void evaluate(EvaluationPlan plan) {
    List<UUID> cases = plan.caseIds();
    for (int start = 0; start < cases.size(); start += CASES_AT_ONCE) {
      List<Promise<Void>> batch =
          cases.subList(start, Math.min(cases.size(), start + CASES_AT_ONCE)).stream()
              .map(caseId -> Async.procedure(this::runCase, plan, caseId))
              .toList();
      Promise.allOf(batch).get();
    }
    activities.finishEvaluation(plan);
  }

  private void runCase(EvaluationPlan plan, UUID caseId) {
    if (plan.talks().contains(caseId)) {
      List<Promise<List<RunResult>>> talks = new ArrayList<>();
      for (int attempt = 0; attempt < plan.runsPerCase(); attempt++) {
        talks.add(Async.function(this::talk, plan, caseId, attempt));
      }
      Promise.allOf(talks).get();
      activities.scoreTalks(plan, caseId, talks.stream().map(Promise::get).toList());
      return;
    }
    List<Promise<RunResult>> runs = new ArrayList<>();
    for (int attempt = 0; attempt < plan.runsPerCase(); attempt++) {
      runs.add(Async.function(this::runOnce, plan, caseId, attempt));
    }
    Promise.allOf(runs).get();
    activities.scoreCase(plan, caseId, runs.stream().map(Promise::get).toList());
  }

  /** The person writes, the agent answers, until the person is done or the agent fails. */
  private List<RunResult> talk(EvaluationPlan plan, UUID caseId, int attempt) {
    List<RunResult> turns = new ArrayList<>(List.of(runOnce(plan, caseId, attempt)));
    while (turns.getLast().status() == RunStatus.FINISHED) {
      RunPlan next = activities.prepareNextTurn(plan, caseId, attempt, turns);
      if (next == null) {
        break;
      }
      turns.add(run(next));
    }
    return turns;
  }

  private RunResult runOnce(EvaluationPlan plan, UUID caseId, int attempt) {
    return run(activities.prepareTestRun(plan, caseId, attempt));
  }

  private RunResult run(RunPlan run) {
    AgentRunWorkflow agent =
        Workflow.newChildWorkflowStub(
            AgentRunWorkflow.class,
            ChildWorkflowOptions.newBuilder()
                .setWorkflowId(run.runId().toString())
                .setTaskQueue(Queues.RUNS)
                .build());
    return agent.run(run);
  }
}
