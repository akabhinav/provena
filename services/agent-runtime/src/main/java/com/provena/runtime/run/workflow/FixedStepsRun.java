package com.provena.runtime.run.workflow;

import com.provena.platform.storage.ContentRef;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunProgress;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunSetup;
import com.provena.runtime.run.model.RunStatus;
import com.provena.runtime.run.rules.ConditionRules;
import com.provena.runtime.run.rules.FixedStepRules;
import com.provena.runtime.run.rules.LimitRules;
import com.provena.spec.FixedStep;
import io.temporal.workflow.Workflow;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Runs a fixed workflow: the steps a person drew, in that order, with no model deciding the path.
 */
final class FixedStepsRun {

  private final RunActivities records = Activities.records();
  private final RunPlan plan;
  private final List<FixedStep> steps;
  private final ToolDesk toolDesk;
  private final StepWork work;
  private final Rounds rounds;
  private final Map<String, Object> results = new LinkedHashMap<>();
  private final Map<String, Object> known = new HashMap<>();
  private RunProgress progress;
  private int done;

  FixedStepsRun(RunPlan plan, RunSetup setup, ToolDesk toolDesk, TeamDesk teamDesk) {
    this.plan = plan;
    this.steps = setup.bundle().spec().steps();
    this.toolDesk = toolDesk;
    this.rounds = new Rounds(steps);
    this.work = new StepWork(plan, toolDesk, new StepCalls(plan, toolDesk, teamDesk));
    this.progress = RunProgress.start(setup, Workflow.currentTimeMillis());
  }

  RunResult run() {
    known.put("input", records.readInput(plan));
    known.put("steps", results);
    try {
      Optional<FixedStep> current = steps.stream().findFirst();
      while (current.isPresent() && current.get().kind() != FixedStep.Kind.END) {
        FixedStep step = current.get();
        Optional<String> stop = reasonToStop(step);
        if (stop.isPresent()) {
          return end(RunStatus.STOPPED, null, stop.get());
        }
        known.put(FixedStepRules.NOT_YET, rounds.stillToCome(step, results));
        StepWork.Outcome outcome = work.carryOut(step, done, known, progress);
        progress = outcome.progress();
        if (outcome.result() != null) {
          results.put(step.id(), outcome.result());
        }
        if (outcome.problem() != null && cannotGoOn(step)) {
          return endAfterProblem(step, outcome.problem());
        }
        current = FixedStepRules.find(steps, nextOf(step, outcome));
      }
      return finish(current.map(FixedStep::answer).orElse(null));
    } catch (FixedStepRules.MissingValueException missing) {
      return end(RunStatus.FAILED, null, missing.getMessage());
    }
  }

  private Optional<String> reasonToStop(FixedStep step) {
    if (toolDesk.stopReason() != null) {
      return Optional.of(toolDesk.stopReason());
    }
    // Each call counts, so a long list cannot do more than the limit allows.
    done += Math.max(1, FixedStepRules.callsIn(step, known));
    if (done > plan.budget().steps()) {
      return Optional.of("The workflow reached its limit of " + plan.budget().steps() + " steps");
    }
    return LimitRules.reached(progress, plan.budget(), Workflow.currentTimeMillis());
  }

  /** A stopped run must not start its plan B. */
  private boolean cannotGoOn(FixedStep step) {
    return step.onFailure() == null || toolDesk.stopReason() != null;
  }

  private RunResult endAfterProblem(FixedStep step, String problem) {
    return toolDesk.stopReason() == null
        ? end(RunStatus.FAILED, null, step.id() + ": " + problem)
        : end(RunStatus.STOPPED, null, toolDesk.stopReason());
  }

  private @Nullable String nextOf(FixedStep step, StepWork.Outcome outcome) {
    if (outcome.problem() != null) {
      return step.onFailure();
    }
    if (step.kind() == FixedStep.Kind.REPEAT) {
      Rounds.Turn turn = rounds.next(step, known);
      results.put(step.id(), turn.result());
      return turn.next();
    }
    boolean goesOn =
        step.kind() != FixedStep.Kind.DECISION || ConditionRules.isTrue(step.when(), known);
    return goesOn ? step.next() : step.otherwise();
  }

  private RunResult finish(@Nullable String answer) {
    String text =
        answer == null ? "All steps are done." : String.valueOf(FixedStepRules.fill(answer, known));
    return end(RunStatus.FINISHED, records.saveAnswer(plan, text), null);
  }

  private RunResult end(RunStatus status, @Nullable ContentRef answer, @Nullable String reason) {
    return new RunResult(
        plan.runId(), status, progress.mark(answer), reason, progress.tokens(), progress.cost());
  }
}
