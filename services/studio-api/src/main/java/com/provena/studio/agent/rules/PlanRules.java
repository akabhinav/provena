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
    watchForHiddenOrders(draft);
    return draft;
  }

  private static AgentType typeIn(JsonNode planned) {
    String wanted = planned.path("type").asString("task");
    return Arrays.stream(AgentType.values())
        .filter(type -> type.name().equalsIgnoreCase(wanted))
        .findFirst()
        .orElse(AgentType.TASK);
  }

  private static void watchForHiddenOrders(ObjectNode draft) {
    if (!(draft.get("guardrails") instanceof ObjectNode guardrails)) {
      return;
    }
    ArrayNode input =
        guardrails.get("input") instanceof ArrayNode named ? named : guardrails.putArray("input");
    boolean isOn =
        input.valueStream().anyMatch(name -> Guardrails.PROMPT_INJECTION.equals(name.asString("")));
    if (!isOn) {
      input.add(Guardrails.PROMPT_INJECTION);
    }
  }
}
