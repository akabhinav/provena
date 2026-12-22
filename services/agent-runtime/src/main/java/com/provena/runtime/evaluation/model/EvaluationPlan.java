package com.provena.runtime.evaluation.model;

import com.provena.platform.security.Caller;
import java.util.List;
import java.util.UUID;

/** What the evaluation workflow has to do: which cases, and how often each one runs. */
public record EvaluationPlan(
    Caller caller, UUID evaluationId, List<UUID> caseIds, int runsPerCase) {

  public EvaluationPlan {
    caseIds = caseIds == null ? List.of() : caseIds;
  }
}
