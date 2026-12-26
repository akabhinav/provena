package com.provena.runtime.run.rules;

import com.provena.contract.completion.ToolOffer;
import com.provena.runtime.memory.rules.MemoryRules;
import com.provena.spec.AgentBundle;
import com.provena.spec.ToolDescription;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Decides which queue a tool call goes to. */
public final class ToolRoutes {

  public static final String SEARCH = "knowledge.search";
  private static final Set<String> SANDBOX_TOOLS = Set.of("code.run", "browser.run");

  private ToolRoutes() {}

  /** Where a call goes. Writes run one after another, everything else at the same time. */
  public enum Route {
    READ,
    WRITE,
    SEARCH,
    TEAM,
    NOTE,
    MEMORY,
    SKILL,
    SLOW_READ
  }

  public static Route routeOf(String tool, AgentBundle bundle) {
    if (SEARCH.equals(tool)) {
      return Route.SEARCH;
    }
    if (TeamRules.DELEGATE.equals(tool) || TalkRules.ASK.equals(tool)) {
      return Route.TEAM;
    }
    if (TalkRules.TELL.equals(tool)) {
      return Route.NOTE;
    }
    if (MemoryRules.isMemoryTool(tool)) {
      return Route.MEMORY;
    }
    if (SkillRules.READ.equals(tool)) {
      return Route.SKILL;
    }
    boolean isWrite = bundle.tool(tool).map(ToolDescription::isWrite).orElse(false);
    if (isWrite) {
      return Route.WRITE;
    }
    return SANDBOX_TOOLS.contains(tool) ? Route.SLOW_READ : Route.READ;
  }

  public static boolean isSandboxTool(String tool) {
    return SANDBOX_TOOLS.contains(tool);
  }

  public static ToolOffer searchOffer() {
    return new ToolOffer(
        SEARCH,
        "Searches the company's documents. Each passage has an ID. "
            + "Cite it in your answer as [source: ID] after every fact that you take from it.",
        Map.of(
            "type", "object",
            "properties",
                Map.of("query", Map.of("type", "string", "description", "What to look for")),
            "required", List.of("query")));
  }
}
