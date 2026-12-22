package com.provena.runtime.evaluation.workflow;

import com.provena.runtime.evaluation.model.EvaluationPlan;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import io.temporal.activity.ActivityInterface;
import java.util.List;
import java.util.UUID;

/** Prepares test runs and scores them. */
@ActivityInterface
public interface EvaluationActivities {
  RunPlan prepareTestRun(EvaluationPlan plan, UUID caseId, int attempt);

  void scoreCase(EvaluationPlan plan, UUID caseId, List<RunResult> results);

  void finishEvaluation(EvaluationPlan plan);
}
