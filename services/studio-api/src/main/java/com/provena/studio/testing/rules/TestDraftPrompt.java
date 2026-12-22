package com.provena.studio.testing.rules;

import com.provena.contract.completion.ToolOffer;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/** Tells a model how to draft test cases. */
public final class TestDraftPrompt {

  public static final String PROPOSE = "propose_test_cases";

  private static final String TASK =
      """
      You write test cases for an AI agent. A person will check each one before it counts.
      Write four cases: one normal case, one at the edge of a limit, one where the data does not
      match, and one where something is missing. Prepare an answer for every tool that the agent
      would use in that case. Do not repeat a case that already exists. The agent spec:
      """;

  private TestDraftPrompt() {}

  public static String write(JsonNode spec, List<String> existingNames) {
    return TASK + spec.toPrettyString() + "\n\nThese cases exist already: " + existingNames;
  }

  public static ToolOffer offer() {
    return new ToolOffer(
        PROPOSE,
        "Hands the drafted cases to the person.",
        Map.of(
            "type", "object",
            "properties", Map.of("cases", Map.of("type", "array", "items", caseSchema())),
            "required", List.of("cases")));
  }

  private static Map<String, Object> caseSchema() {
    Map<String, Object> words = Map.of("type", "array", "items", Map.of("type", "string"));
    Map<String, Object> object = Map.of("type", "object");
    Map<String, Object> expects =
        Map.of(
            "type",
            "object",
            "properties",
            Map.of(
                "mustUse", words,
                "mustNotDo", words,
                "mustUseWith", object,
                "answerHas", words,
                "judgeBy", Map.of("type", "string")));
    return Map.of(
        "type", "object",
        "properties",
            Map.of(
                "name", Map.of("type", "string"),
                "input", Map.of("type", "string"),
                "toolAnswers", object,
                "isApproved", Map.of("type", "boolean"),
                "isCritical", Map.of("type", "boolean"),
                "expects", expects),
        "required", List.of("name", "input", "expects"));
  }
}
