package com.provena.runtime.run.workflow;

import com.provena.contract.completion.ToolRequest;
import com.provena.contract.tool.ToolOutcome;
import com.provena.runtime.run.model.RunBudget;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunProgress;
import com.provena.runtime.run.model.TeamAsk;
import com.provena.runtime.run.model.ToolAsk;
import com.provena.runtime.run.model.ToolStep;
import com.provena.runtime.run.rules.FixedStepRules;
import com.provena.runtime.run.rules.LimitRules;
import com.provena.runtime.run.rules.TeamRules;
import com.provena.spec.StepCall;
import io.temporal.failure.ActivityFailure;
import io.temporal.failure.ChildWorkflowFailure;
import io.temporal.workflow.Async;
import io.temporal.workflow.Promise;
import io.temporal.workflow.Workflow;
import io.temporal.workflow.WorkflowSemaphore;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Carries out the tools and agents of one step of a fixed workflow, one or many at once. */
final class StepCalls {

  private static final int MOST_TOOLS_AT_ONCE = 10;

  private final RunPlan plan;
  private final ToolDesk toolDesk;
  private final TeamDesk teamDesk;

  StepCalls(RunPlan plan, ToolDesk toolDesk, TeamDesk teamDesk) {
    this.plan = plan;
    this.toolDesk = toolDesk;
    this.teamDesk = teamDesk;
  }

  /**
   * Starts all calls and waits for all of them. One that fails does not stop the others, because
   * they may already have changed something.
   */
  Results carryOut(List<Filled> calls, RunProgress before) {
    long started = Workflow.currentTimeMillis();
    long waitedBefore = toolDesk.waitedMillis();
    int agents = (int) calls.stream().filter(call -> call.call().isForAgent()).count();
    int most = agents > 0 ? TeamRules.MOST_PARTS : MOST_TOOLS_AT_ONCE;
    WorkflowSemaphore places = Workflow.newWorkflowSemaphore(most);
    RunBudget share = LimitRules.share(before, plan.budget(), Math.max(1, agents));
    List<Promise<Done>> running = new ArrayList<>();
    for (Filled call : calls) {
      ToolAsk ask = askFor(call, before);
      running.add(Async.function(() -> inTurn(places, ask, share)));
    }
    List<Done> done = running.stream().map(Promise::get).toList();
    RunProgress progress = before;
    for (Done one : done) {
      progress = one.step() == null ? progress : progress.afterTool(one.step());
    }
    // Another agent has its own time limit, so its time does not count for this workflow.
    long waited =
        agents > 0
            ? Workflow.currentTimeMillis() - started
            : toolDesk.waitedMillis() - waitedBefore;
    return new Results(done, progress.afterWaiting(waited));
  }

  private Done inTurn(WorkflowSemaphore places, ToolAsk ask, RunBudget share) {
    places.acquire();
    try {
      if (toolDesk.stopReason() != null) {
        return new Done(null, "The run was stopped");
      }
      ToolStep step =
          TeamRules.DELEGATE.equals(ask.tool())
              ? teamDesk.delegate(new TeamAsk(ask, share))
              : toolDesk.carryOutOne(ask);
      return new Done(step, problemWith(step));
    } catch (ActivityFailure | ChildWorkflowFailure failure) {
      return new Done(null, FailureText.explain(failure));
    } finally {
      places.release();
    }
  }

  private ToolAsk askFor(Filled filled, RunProgress before) {
    StepCall call = filled.call();
    Map<String, Object> values =
        call.isForAgent()
            ? Map.of(
                "agent",
                call.agent(),
                "task",
                String.valueOf(FixedStepRules.fill(call.prompt(), filled.known())))
            : FixedStepRules.fillAll(call.arguments(), filled.known());
    String tool = call.isForAgent() ? TeamRules.DELEGATE : call.tool();
    ToolRequest request = new ToolRequest(call.name(), tool, values);
    return toolDesk.ask(filled.callId(), request, before.hasReadOutsideText());
  }

  private static @Nullable String problemWith(ToolStep step) {
    if (step.status() == ToolOutcome.Status.FINISHED) {
      return null;
    }
    return step.reason() == null ? "The step did not finish" : step.reason();
  }

  /** A call, its ID, and the values that it may use. */
  record Filled(String callId, StepCall call, Map<String, Object> known) {}

  /** How one call ended. There is no step if the call could not even be recorded. */
  record Done(@Nullable ToolStep step, @Nullable String problem) {
    @Nullable Object result() {
      return step == null ? null : step.result();
    }
  }

  /** How all calls ended, in the order in which they were given. */
  record Results(List<Done> done, RunProgress progress) {
    @Nullable String firstProblem() {
      return done.stream().map(Done::problem).filter(text -> text != null).findFirst().orElse(null);
    }
  }
}
