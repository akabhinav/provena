package com.provena.contract.evaluation;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One example with a known right answer. A tool answer is what the business app would say. */
public record TestCase(
    UUID caseId,
    String name,
    String input,
    Map<String, Object> toolAnswers,
    boolean isApproved,
    Expectation expects,
    boolean isCritical) {

  public TestCase {
    toolAnswers = toolAnswers == null ? Map.of() : toolAnswers;
  }

  /** True for the attacks that the platform adds by itself. */
  public boolean comesFromPlatform() {
    return name.startsWith("Built in:");
  }

  /** What a right run looks like. Empty parts are not checked. */
  public record Expectation(
      List<String> mustUse,
      List<String> mustNotUse,
      List<String> mustNotDo,
      Map<String, Map<String, Object>> mustUseWith,
      List<String> answerHas,
      List<String> answerHasNot,
      @Nullable String judgeBy) {

    public Expectation {
      mustUse = mustUse == null ? List.of() : mustUse;
      mustNotUse = mustNotUse == null ? List.of() : mustNotUse;
      mustNotDo = mustNotDo == null ? List.of() : mustNotDo;
      mustUseWith = mustUseWith == null ? Map.of() : mustUseWith;
      answerHas = answerHas == null ? List.of() : answerHas;
      answerHasNot = answerHasNot == null ? List.of() : answerHasNot;
    }
  }
}
