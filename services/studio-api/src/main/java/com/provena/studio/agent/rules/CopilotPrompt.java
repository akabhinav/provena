package com.provena.studio.agent.rules;

import com.provena.contract.completion.ToolOffer;
import com.provena.spec.ToolDescription;
import com.provena.spec.design.DesignFacts;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;

/** Tells the copilot what it may do, and what this company has. */
public final class CopilotPrompt {

  public static final String PROPOSE = "propose_spec_changes";

  private static final String TASK =
      """
      You help people build AI agents in Provena. The person describes what they want in plain words.
      You answer in plain words and propose edits to the agent spec with the tool propose_spec_changes.

      Rules:
      - Propose the smallest set of edits that does what the person asked. Never change anything else.
      - Use only tools, knowledge and agents from the lists below. If something is missing, say so.
      - A tool that writes needs an approver. A tool that moves money needs a limit and record checks.
      - Prefer asking a person first. Never make an agent more free unless the person asks for that.
      - If the request is unclear, ask one short question and propose nothing.
      - For a whole process, propose all steps of a workflow at once, and connect every one of them.
        Use "together" for parts that do not depend on each other, "each" for a list, "wait" for time,
        "agent" for work that needs judgement, and "fields" when a decision needs what a model found.
        Use "repeat" to go back until a check says that the result is good, and "vote" when several
        agents should judge the same question. A model may read "{{steps.name.text}}" of the round
        before. Add "memory" only if the agent should keep something from one run to the next.
        Give each step that can fail an "on_failure" step, so that a person hears about it.
      - Paths are JSON pointers, such as /role or /tools/0/autonomy. "add" appends to a list.
      """;

  private CopilotPrompt() {}

  public static String write(JsonNode spec, DesignFacts facts, String schema) {
    String tools =
        facts.tools().values().stream()
            .map(tool ->
                "- "
                    + tool.name()
                    + " ("
                    + tool.risk().name().toLowerCase(Locale.ROOT)
                    + "): "
                    + tool.description()
                    + " Fields: "
                    + fieldsOf(tool))
            .sorted()
            .collect(Collectors.joining("\n"));
    return TASK
        + "\nTools:\n"
        + (tools.isEmpty() ? "none" : tools)
        + "\n\nKnowledge: "
        + facts.knowledgeSources()
        + "\nOther agents: "
        + facts.otherAgents().keySet()
        + "\n\nThe JSON schema of a spec:\n"
        + schema
        + "\n\nThe current spec:\n"
        + spec.toPrettyString();
  }

  public static ToolOffer offer() {
    Map<String, Object> change =
        Map.of(
            "type", "object",
            "properties",
                Map.of(
                    "kind", Map.of("type", "string", "enum", List.of("set", "add", "remove")),
                    "path", Map.of("type", "string"),
                    "value", Map.of("description", "The new value. Leave it out for remove.")),
            "required", List.of("kind", "path"));
    return new ToolOffer(
        PROPOSE,
        "Shows the person a set of edits. They decide whether to accept them.",
        Map.of(
            "type", "object",
            "properties",
                Map.of(
                    "explanation",
                        Map.of(
                            "type",
                            "string",
                            "description",
                            "What changes, in one or two sentences"),
                    "changes", Map.of("type", "array", "items", change)),
            "required", List.of("explanation", "changes")));
  }

  private static Set<?> fieldsOf(ToolDescription tool) {
    return tool.inputSchema().get("properties") instanceof Map<?, ?> fields
        ? new TreeSet<>(fields.keySet())
        : Set.of();
  }
}
