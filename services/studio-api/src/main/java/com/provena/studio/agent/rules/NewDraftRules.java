package com.provena.studio.agent.rules;

import com.provena.spec.AgentType;
import com.provena.spec.Guardrails;
import com.provena.spec.SpecJson;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/** Makes the first draft of a new agent. Its limits are small, so a mistake stays cheap. */
public final class NewDraftRules {

  private static final int LONGEST_SHORT_NAME = 48;

  private NewDraftRules() {}

  public static JsonNode firstDraft(String name, AgentType type) {
    Map<String, Object> draft = new LinkedHashMap<>();
    draft.put("id", shortNameOf(name));
    draft.put("name", name);
    draft.put("type", type);
    draft.put("role", "Describe in plain words what " + name + " does, and what it must never do.");
    draft.put("model", Map.of("tier", "balanced", "fallback", "fast"));
    draft.put("tools", List.of());
    draft.put(
        "guardrails",
        Map.of(
            "input",
            List.of(Guardrails.PROMPT_INJECTION),
            "output",
            List.of(Guardrails.ANSWER_CHECK)));
    draft.put(
        "limits",
        Map.of(
            "steps",
            12,
            "minutes",
            10,
            "tokens",
            50_000,
            "cost",
            Map.of("amount", 20, "currency", "INR")));
    draft.put("rollout", Map.of("start_in", "suggest"));
    return SpecJson.MAPPER.valueToTree(draft);
  }

  public static String shortNameOf(String name) {
    String words =
        name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^[^a-z]+|-$", "");
    String shorter =
        words.length() > LONGEST_SHORT_NAME ? words.substring(0, LONGEST_SHORT_NAME) : words;
    return shorter.length() < 2 ? "agent-" + shorter : shorter;
  }
}
