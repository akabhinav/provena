package com.provena.spec.design;

import com.provena.spec.AgentSpec;
import com.provena.spec.Guardrails;
import java.util.List;

/** An agent that must cite a source needs a source to cite. */
final class AnswersMustCite implements DesignRule {

  @Override
  public List<DesignProblem> check(AgentSpec spec, DesignFacts facts) {
    boolean mustCite = spec.guardrails().output().contains(Guardrails.MUST_CITE_SOURCE);
    if (!mustCite || !spec.knowledge().isEmpty()) {
      return List.of();
    }
    return List.of(
        DesignProblem.withoutFix(
            "nothing-to-cite",
            "Answers must cite a source, but this agent has no knowledge to cite.",
            "/knowledge"));
  }
}
