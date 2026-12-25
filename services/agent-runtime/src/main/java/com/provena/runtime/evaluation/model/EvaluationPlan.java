package com.provena.runtime.evaluation.model;

import com.provena.platform.security.Caller;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * What the evaluation workflow has to do: which cases, how often each one runs, and which ones are
 * talks with a played person.
 */
public record EvaluationPlan(
    Caller caller, UUID evaluationId, List<UUID> caseIds, int runsPerCase, Set<UUID> talks) {

  public EvaluationPlan {
    caseIds = caseIds == null ? List.of() : caseIds;
    talks = talks == null ? Set.of() : talks;
  }
}
