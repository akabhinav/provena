package com.provena.runtime.run.workflow;

import com.provena.contract.completion.StopReason;
import com.provena.contract.completion.ToolRequest;
import com.provena.contract.tool.ToolOutcome;
import com.provena.platform.storage.ContentRef;
import com.provena.runtime.run.model.ModelAsk;
import com.provena.runtime.run.model.ModelStep;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunProgress;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunSetup;
import com.provena.runtime.run.model.RunStatus;
import com.provena.runtime.run.model.ToolStep;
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

  private final ModelActivities models = Activities.models();
  private final RunActivities records = Activities.records();
  private final RunPlan plan;
  private final RunSetup setup;
  private final ToolDesk toolDesk;
  private final Map<String, Object> results = new LinkedHashMap<>();
  private RunProgress progress;

  FixedStepsRun(RunPlan plan, RunSetup setup, ToolDesk toolDesk) {
    this.plan = plan;
    this.setup = setup;
    this.toolDesk = toolDesk;
    this.progress = RunProgress.start(setup, Workflow.currentTimeMillis());
  }

  RunResult run() {
    List<FixedStep> steps = setup.bundle().spec().steps();
    Map<String, Object> known = new HashMap<>();
    known.put("input", records.readInput(plan));
    known.put("steps", results);
    Optional<FixedStep> current = steps.stream().findFirst();
    int done = 0;
    try {
      while (current.isPresent() && current.get().kind() != FixedStep.Kind.END) {
        Optional<String> stop = reasonToStop(++done);
        if (stop.isPresent()) {
          return end(RunStatus.STOPPED, null, stop.get());
        }
        Optional<String> problem = runStep(current.get(), done, known);
        if (problem.isPresent()) {
          return end(RunStatus.FAILED, null, current.get().id() + ": " + problem.get());
        }
        current = FixedStepRules.find(steps, nextOf(current.get(), known));
      }
      String answer = current.map(FixedStep::answer).orElse(null);
      String text =
          answer == null
              ? "All steps are done."
              : String.valueOf(FixedStepRules.fill(answer, known));
      return end(RunStatus.FINISHED, records.saveAnswer(plan, text), null);
    } catch (FixedStepRules.MissingValueException missing) {
      return end(RunStatus.FAILED, null, missing.getMessage());
    }
  }

  private Optional<String> reasonToStop(int stepNumber) {
    if (toolDesk.stopReason() != null) {
      return Optional.of(toolDesk.stopReason());
    }
    if (stepNumber > plan.budget().steps()) {
      return Optional.of("The workflow reached its limit of " + plan.budget().steps() + " steps");
    }
    return LimitRules.reached(progress, plan.budget(), Workflow.currentTimeMillis());
  }

  private Optional<String> runStep(FixedStep step, int number, Map<String, Object> known) {
    return switch (step.kind()) {
      case TOOL -> useTool(step, number, known);
      case MODEL -> askModel(step, number, known);
      case DECISION, END -> Optional.empty();
    };
  }

  private Optional<String> useTool(FixedStep step, int number, Map<String, Object> known) {
    ToolRequest request =
        new ToolRequest(step.id(), step.tool(), FixedStepRules.fillAll(step.arguments(), known));
    String callId = plan.runId() + ":" + number + ":" + step.id();
    long waitedBefore = toolDesk.waitedMillis();
    ToolStep done =
        toolDesk.carryOutOne(toolDesk.ask(callId, request, progress.hasReadOutsideText()));
    progress = progress.afterTool(done).afterWaiting(toolDesk.waitedMillis() - waitedBefore);
    if (done.status() != ToolOutcome.Status.FINISHED) {
      return Optional.of(done.reason() == null ? "The step did not finish" : done.reason());
    }
    results.put(step.id(), done.result());
    return Optional.empty();
  }

  private Optional<String> askModel(FixedStep step, int number, Map<String, Object> known) {
    String prompt = String.valueOf(FixedStepRules.fill(step.prompt(), known));
    ModelStep said =
        models.askModel(new ModelAsk(plan, progress, number + "-" + step.id(), prompt));
    progress = progress.afterModel(said);
    if (said.answer() == null || said.stop() == StopReason.DECLINED) {
      return Optional.of("The model gave no answer");
    }
    results.put(step.id(), Map.of("text", said.text()));
    return Optional.empty();
  }

  private @Nullable String nextOf(FixedStep step, Map<String, Object> known) {
    boolean goesOn =
        step.kind() != FixedStep.Kind.DECISION || FixedStepRules.isTrue(step.when(), known);
    return goesOn ? step.next() : step.otherwise();
  }

  private RunResult end(RunStatus status, @Nullable ContentRef answer, @Nullable String reason) {
    return new RunResult(plan.runId(), status, answer, reason, progress.tokens(), progress.cost());
  }
}
