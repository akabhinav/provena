package com.provena.studio.agent.model;

import com.provena.contract.evaluation.TestCase;
import com.provena.spec.design.DesignProblem;
import java.util.List;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/** Either questions to the person, or the design of an agent. Nothing exists before they agree. */
public record AgentPlan(List<Question> questions, @Nullable Design design) {

  /** Something that would change the design, with the most likely answers. */
  public record Question(String question, List<String> choices) {}

  /** The plan in words for the person, and the spec that belongs to it. */
  public record Design(
      Words words, JsonNode spec, List<TestCase> tests, List<DesignProblem> problems) {}

  /** What the person reads before they decide. */
  public record Words(
      String name,
      String summary,
      List<String> does,
      List<String> never,
      String doneWhen,
      List<String> missing) {

    public Words {
      does = does == null ? List.of() : does;
      never = never == null ? List.of() : never;
      missing = missing == null ? List.of() : missing;
    }
  }
}
