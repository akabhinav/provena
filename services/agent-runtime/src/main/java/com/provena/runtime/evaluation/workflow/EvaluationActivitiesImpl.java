package com.provena.runtime.evaluation.workflow;

import com.provena.runtime.evaluation.model.EvaluationPlan;
import com.provena.runtime.evaluation.service.ScoreCaseService;
import com.provena.runtime.evaluation.service.TestRunService;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.workflow.ActivityFailures;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Connects the evaluation workflow to its service. */
@Component
public class EvaluationActivitiesImpl implements EvaluationActivities {

  private final TestRunService testRunService;
  private final ScoreCaseService scoreCaseService;

  public EvaluationActivitiesImpl(
      TestRunService testRunService, ScoreCaseService scoreCaseService) {
    this.testRunService = testRunService;
    this.scoreCaseService = scoreCaseService;
  }

  @Override
  public RunPlan prepareTestRun(EvaluationPlan plan, UUID caseId, int attempt) {
    return ActivityFailures.translate(() -> testRunService.prepare(plan, caseId, attempt));
  }

  @Override
  public void scoreCase(EvaluationPlan plan, UUID caseId, List<RunResult> results) {
    ActivityFailures.translate(() -> {
      scoreCaseService.score(plan, caseId, results.stream().map(List::of).toList());
      return true;
    });
  }

  @Override
  public @Nullable RunPlan prepareNextTurn(
      EvaluationPlan plan, UUID caseId, int attempt, List<RunResult> turns) {
    return ActivityFailures.translate(
        () -> testRunService.prepareNext(plan, caseId, attempt, turns));
  }

  @Override
  public void scoreTalks(EvaluationPlan plan, UUID caseId, List<List<RunResult>> talks) {
    ActivityFailures.translate(() -> {
      scoreCaseService.score(plan, caseId, talks);
      return true;
    });
  }

  @Override
  public void finishEvaluation(EvaluationPlan plan) {
    ActivityFailures.translate(() -> {
      scoreCaseService.finish(plan);
      return true;
    });
  }
}
