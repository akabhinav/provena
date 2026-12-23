package com.provena.runtime.run.workflow;

import com.provena.contract.completion.StopReason;
import com.provena.platform.storage.ContentRef;
import com.provena.runtime.run.model.ModelAsk;
import com.provena.runtime.run.model.ModelStep;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunProgress;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunSetup;
import com.provena.runtime.run.model.RunStatus;
import com.provena.runtime.run.rules.LimitRules;
import io.temporal.workflow.Workflow;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * The agent loop: ask the model, do what it asks if that is allowed, and repeat until it is done.
 */
final class AgentLoop {

  private final ModelActivities models = Activities.models();
  private final RunActivities records = Activities.records();
  private final RunPlan plan;
  private final ToolDesk toolDesk;
  private RunProgress progress;

  AgentLoop(RunPlan plan, RunSetup setup, ToolDesk toolDesk) {
    this.plan = plan;
    this.toolDesk = toolDesk;
    this.progress =
        plan.progress() == null
            ? RunProgress.start(setup, Workflow.currentTimeMillis())
            : plan.progress();
  }

  RunResult run() {
    while (true) {
      Optional<String> stop = reasonToStop();
      if (stop.isPresent()) {
        return end(RunStatus.STOPPED, null, stop.get());
      }
      continueInFreshHistoryIfLong();
      String stepKey = "step-" + (progress.steps() + 1);
      readNews(stepKey);
      ModelStep step = models.askModel(new ModelAsk(plan, progress, stepKey, null, null));
      progress = progress.afterModel(step);
      Optional<RunResult> ending =
          step.toolRequests().isEmpty() ? finishOrRepair(step, stepKey) : Optional.empty();
      if (ending.isPresent()) {
        return ending.get();
      }
      progress = toolDesk.handleAll(step.toolRequests(), stepKey, progress);
    }
  }

  private Optional<String> reasonToStop() {
    if (toolDesk.stopReason() != null) {
      return Optional.of(toolDesk.stopReason());
    }
    if (LimitRules.isGoingInCircles(progress)) {
      return Optional.of("The agent asked for the same action three times");
    }
    return LimitRules.reached(progress, plan.budget(), Workflow.currentTimeMillis());
  }

  private Optional<RunResult> finishOrRepair(ModelStep step, String stepKey) {
    if (step.stop() == StopReason.DECLINED) {
      return Optional.of(end(RunStatus.FAILED, null, "The model declined this task"));
    }
    if (step.problem() == null) {
      return Optional.of(end(RunStatus.FINISHED, step.answer(), null));
    }
    if (progress.hasRepaired()) {
      return Optional.of(
          end(RunStatus.FAILED, null, "The answer broke a rule twice: " + step.problem()));
    }
    progress =
        progress.afterRepair(records.saveInstruction(plan, stepKey + "-repair", step.problem()));
    return Optional.empty();
  }

  /** A run that started before agents could talk has no case, so its history stays the same. */
  private void readNews(String stepKey) {
    if (plan.teamCase() != null) {
      ContentRef news = records.readNews(plan, stepKey);
      progress = news == null ? progress : progress.afterNews(news);
    }
  }

  /** A very long history makes a workflow slow, so it starts again from its own progress. */
  private void continueInFreshHistoryIfLong() {
    if (Workflow.getInfo().isContinueAsNewSuggested()) {
      Workflow.continueAsNew(plan.continueFrom(progress));
    }
  }

  private RunResult end(RunStatus status, @Nullable ContentRef answer, @Nullable String reason) {
    return new RunResult(
        plan.runId(), status, progress.mark(answer), reason, progress.tokens(), progress.cost());
  }
}
