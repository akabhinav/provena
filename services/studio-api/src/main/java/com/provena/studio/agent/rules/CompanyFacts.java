package com.provena.studio.agent.rules;

import com.provena.spec.ToolDescription;
import com.provena.spec.design.DesignFacts;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** Lists for a model what a company has: tools, documents and agents. */
final class CompanyFacts {

  private CompanyFacts() {}

  static String write(DesignFacts facts) {
    String tools =
        facts.tools().values().stream()
            .map(CompanyFacts::lineOf)
            .sorted()
            .collect(Collectors.joining("\n"));
    return "\nTools:\n"
        + (tools.isEmpty() ? "none" : tools)
        + "\n\nKnowledge: "
        + facts.knowledgeSources()
        + "\nOther agents: "
        + facts.otherAgents().keySet();
  }

  private static String lineOf(ToolDescription tool) {
    return "- "
        + tool.name()
        + " ("
        + tool.risk().name().toLowerCase(Locale.ROOT)
        + "): "
        + tool.description()
        + " Fields: "
        + fieldsOf(tool);
  }

  private static Set<?> fieldsOf(ToolDescription tool) {
    return tool.inputSchema().get("properties") instanceof Map<?, ?> fields
        ? new TreeSet<>(fields.keySet())
        : Set.of();
  }
}
