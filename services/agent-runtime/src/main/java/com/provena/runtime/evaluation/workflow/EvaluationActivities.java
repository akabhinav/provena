package com.provena.runtime.evaluation.workflow;

import com.provena.runtime.evaluation.model.EvaluationPlan;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import io.temporal.activity.ActivityInterface;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Prepares test runs and scores them. */
@ActivityInterface
public interface EvaluationActivities {
  RunPlan prepareTestRun(EvaluationPlan plan, UUID caseId, int attempt);

  void scoreCase(EvaluationPlan plan, UUID caseId, List<RunResult> results);

  /** The next turn of a talk with a played person, or nothing if the talk is over. */
  @Nullable RunPlan prepareNextTurn(
      EvaluationPlan plan, UUID caseId, int attempt, List<RunResult> turns);

  /** Scores a case in which each try was a whole talk. */
  void scoreTalks(EvaluationPlan plan, UUID caseId, List<List<RunResult>> talks);

  void finishEvaluation(EvaluationPlan plan);
}
