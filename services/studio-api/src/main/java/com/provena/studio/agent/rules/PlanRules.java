package com.provena.studio.agent.rules;

import com.provena.spec.AgentType;
import com.provena.spec.Guardrails;
import java.util.Arrays;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Turns what a model planned into a careful first draft. */
public final class PlanRules {

  /** The name and the start in suggest mode are not for the model to decide. */
  private static final List<String> TAKEN_OVER =
      List.of(
          "role",
          "model",
          "knowledge",
          "tools",
          "guardrails",
          "limits",
          "release",
          "team",
          "steps",
          "watch",
          "memory",
          "skills",
          "sandbox");

  private PlanRules() {}

  public static ObjectNode draftFrom(String name, JsonNode planned) {
    ObjectNode draft = (ObjectNode) NewDraftRules.firstDraft(name, typeIn(planned));
    TAKEN_OVER.stream()
        .filter(planned::hasNonNull)
        .forEach(part -> draft.set(part, planned.get(part)));
    switchOnChecks(draft);
    return draft;
  }

  private static AgentType typeIn(JsonNode planned) {
    String wanted = planned.path("type").asString("task");
    return Arrays.stream(AgentType.values())
        .filter(type -> type.name().equalsIgnoreCase(wanted))
        .findFirst()
        .orElse(AgentType.TASK);
  }

  /** A model may add checks, but it cannot leave out these two. */
  private static void switchOnChecks(ObjectNode draft) {
    ObjectNode guardrails =
        draft.get("guardrails") instanceof ObjectNode named ? named : draft.putObject("guardrails");
    switchOn(guardrails, "input", Guardrails.PROMPT_INJECTION);
    switchOn(guardrails, "output", Guardrails.ANSWER_CHECK);
  }

  private static void switchOn(ObjectNode guardrails, String side, String check) {
    ArrayNode checks =
        guardrails.get(side) instanceof ArrayNode named ? named : guardrails.putArray(side);
    if (checks.valueStream().noneMatch(name -> check.equals(name.asString("")))) {
      checks.add(check);
    }
  }
}
