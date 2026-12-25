package com.provena.contract.evaluation;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The result of an evaluation, case by case. */
public record EvaluationReport(UUID evaluationId, boolean isFinished, List<CaseResult> results) {

  public EvaluationReport {
    results = results == null ? List.of() : results;
  }

  /** How one case did over all of its runs. */
  public record CaseResult(
      UUID caseId,
      int runs,
      int passed,
      List<String> problems,
      BigDecimal cost,
      @Nullable UUID exampleRunId,
      List<MetricScore> scores) {

    public CaseResult {
      problems = problems == null ? List.of() : problems;
      scores = scores == null ? List.of() : scores;
    }
  }
}
