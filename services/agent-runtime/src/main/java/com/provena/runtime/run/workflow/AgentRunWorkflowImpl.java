package com.provena.runtime.run.workflow;

import com.provena.runtime.approval.model.PersonDecision;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunSetup;
import com.provena.runtime.run.model.RunStatus;
import io.temporal.failure.ActivityFailure;
import io.temporal.failure.ChildWorkflowFailure;
import io.temporal.workflow.Workflow;
import java.math.BigDecimal;

/** Picks how the agent works, runs it, and always saves how it ended. */
public class AgentRunWorkflowImpl implements AgentRunWorkflow {

  private final RunActivities records = Activities.records();
  private final PersonDesk personDesk = new PersonDesk(records);
  private final TeamDesk teamDesk = new TeamDesk(records);

  @Override
  public RunResult run(RunPlan plan) {
    RunResult result = work(plan);
    records.finish(plan, result);
    if (plan.replyTo() != null) {
      sendReply(plan, result);
    }
    if (plan.parent() == null) {
      askJudge(plan, result);
    }
    return result;
  }

  @Override
  public void decide(PersonDecision decision) {
    personDesk.receive(decision);
  }

  @Override
  public void stop(String reason) {
    personDesk.stop(reason);
    teamDesk.stopAll(reason);
  }

  private RunResult work(RunPlan plan) {
    try {
      RunSetup setup = records.prepare(plan);
      ToolDesk toolDesk = new ToolDesk(plan, setup.bundle(), personDesk, teamDesk);
      return switch (setup.bundle().spec().type()) {
        case WORKFLOW -> new FixedStepsRun(plan, setup, toolDesk, teamDesk).run();
        case CUSTOM -> new CustomRun(plan, setup, toolDesk).run();
        default -> new AgentLoop(plan, setup, toolDesk).run();
      };
    } catch (ActivityFailure | ChildWorkflowFailure failure) {
      return new RunResult(
          plan.runId(), RunStatus.FAILED, null, FailureText.explain(failure), 0, BigDecimal.ZERO);
    }
  }

  /** Tests have their own checks. The work of a team is judged as a whole, at its lead. */
  private void askJudge(RunPlan plan, RunResult result) {
    try {
      if (plan.isTrial()) {
        Activities.judge().compareWithPeople(plan, result);
      } else if (!plan.isTest() && result.status() == RunStatus.FINISHED && isMeasured()) {
        Activities.judge().measure(plan, result);
      }
    } catch (ActivityFailure failure) {
      Workflow.getLogger(AgentRunWorkflowImpl.class).warn("The judge gave no view", failure);
    }
  }

  /** A run that an older release has started must go on in the same way as it began. */
  private static boolean isMeasured() {
    return Workflow.getVersion("measure-real-runs", Workflow.DEFAULT_VERSION, 1)
        != Workflow.DEFAULT_VERSION;
  }

  private void sendReply(RunPlan plan, RunResult result) {
    try {
      Activities.replies().reply(plan, result);
    } catch (ActivityFailure failure) {
      // The run itself is done and saved. The answer can still be read in the studio.
      Workflow.getLogger(AgentRunWorkflowImpl.class).warn("The reply could not be sent", failure);
    }
  }
}
