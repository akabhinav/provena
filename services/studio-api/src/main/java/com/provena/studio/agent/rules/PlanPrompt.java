package com.provena.studio.agent.rules;

import com.provena.contract.completion.ToolOffer;
import com.provena.spec.design.DesignFacts;
import com.provena.studio.testing.rules.TestDraftPrompt;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/** Tells a model how to turn one wish into the design of an agent. */
public final class PlanPrompt {

  public static final String ASK = "ask_questions";
  public static final String PROPOSE = "propose_agent";

  private static final String TASK =
      """
      You plan AI agents in Provena. A person says in plain words what they want. You hand back the
      whole design and test cases. The person sees your plan and decides.

      If an answer would change the design, such as who approves or what the limit is, ask first with
      ask_questions: at most three short questions, each with two to four likely answers. Do not ask
      what you can see below, and do not ask about technology. If the wish is clear, propose at once.

      Rules for the design:
      - Choose the simplest type that does the work: "task" for one job, "assistant" for a talk,
        "watcher" for a schedule, "workflow" only when the steps must always be the same, and "team"
        only when several agents from the list below are needed.
      - Use only tools, knowledge and agents from the lists below, and only those that it needs. What
        is missing stands in "missing", in words that the person can act on.
      - A tool that only reads has the autonomy "act". A tool that writes has "ask_first" and an
        approver. Never let an agent act alone with money unless the person named an amount.
      - Limits fit the work and stay small.
      - Write three to five test cases: a normal one, one where something does not match, one where
        something is missing, and what the agent must never do. Prepare an answer for each tool.
      """;

  private PlanPrompt() {}

  public static String write(DesignFacts facts, String schema) {
    return TASK
        + "\n"
        + WritingAdvice.ROLE
        + CompanyFacts.write(facts)
        + "\n\nThe JSON schema of a spec:\n"
        + schema;
  }

  /** A second plan differs only where the person asked for it. */
  public static String keep(@Nullable JsonNode before) {
    return before == null
        ? ""
        : "\n\nYour last plan is below. Change what the person asked for, and keep the rest.\n"
            + before;
  }

  /** Questions come once at most. After the answers, the person wants to see a plan. */
  public static List<ToolOffer> offers(boolean mayAsk) {
    List<ToolOffer> offers = new ArrayList<>();
    if (mayAsk) {
      offers.add(askOffer());
    }
    offers.add(proposeOffer());
    return offers;
  }

  private static ToolOffer askOffer() {
    Map<String, Object> question =
        Map.of(
            "type", "object",
            "properties",
                Map.of("question", Map.of("type", "string"), "choices", texts("Likely answers")),
            "required", List.of("question", "choices"));
    Map<String, Object> questions =
        Map.of("type", "array", "minItems", 1, "maxItems", 3, "items", question);
    return new ToolOffer(
        ASK,
        "Asks the person what would change the design.",
        Map.of(
            "type",
            "object",
            "properties",
            Map.of("questions", questions),
            "required",
            List.of("questions")));
  }

  private static ToolOffer proposeOffer() {
    Map<String, Object> fields =
        Map.of(
            "name", text("What people call it, two to four words"),
            "summary", text("What it does for the person, in one or two sentences"),
            "does", texts("What it does, step by step, in plain words"),
            "never", texts("What it never does"),
            "doneWhen", text("How a person sees that the work is done well"),
            "missing", texts("What a person must connect or add first"),
            "spec", Map.of("type", "object", "description", "The spec, without id and name"),
            "tests", Map.of("type", "array", "items", TestDraftPrompt.caseSchema()));
    return new ToolOffer(
        PROPOSE,
        "Shows the person the plan of the agent.",
        Map.of(
            "type",
            "object",
            "properties",
            fields,
            "required",
            List.of("name", "summary", "does", "never", "doneWhen", "spec", "tests")));
  }

  private static Map<String, Object> text(String description) {
    return Map.of("type", "string", "description", description);
  }

  private static Map<String, Object> texts(String description) {
    return Map.of("type", "array", "description", description, "items", Map.of("type", "string"));
  }
}
