package com.provena.runtime.run.rules;

import com.provena.contract.completion.ToolOffer;
import com.provena.spec.AgentSpec;
import com.provena.spec.TeamMember;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Decides how work may be shared in a team. */
public final class TeamRules {

  public static final String DELEGATE = "team.delegate";
  public static final int MOST_PARTS = 5;
  private static final int DEEPEST_TEAM = 2;

  private TeamRules() {}

  public static Optional<String> refusal(AgentSpec master, String memberName, int depth) {
    if (depth >= DEEPEST_TEAM) {
      return Optional.of("Work can be handed over only twice in a row. Do this part yourself");
    }
    boolean isMember = master.team().stream().anyMatch(member -> member.agent().equals(memberName));
    return isMember
        ? Optional.empty()
        : Optional.of("There is no team member called " + memberName);
  }

  public static ToolOffer offer(AgentSpec master) {
    String members =
        master.team().stream()
            .map(member -> member.agent() + ": " + member.purpose())
            .collect(Collectors.joining("\n"));
    Map<String, Object> fields =
        Map.of(
            "agent",
                Map.of(
                    "type",
                    "string",
                    "enum",
                    master.team().stream().map(TeamMember::agent).toList()),
            "task",
                Map.of(
                    "type",
                    "string",
                    "description",
                    "The full task, with every fact that is needed"));
    return new ToolOffer(
        DELEGATE,
        "Hands one part of the task to a team member and waits for the result. Ask for up to "
            + MOST_PARTS
            + " parts at once if they do not depend on each other. Members:\n"
            + members,
        Map.of("type", "object", "properties", fields, "required", List.of("agent", "task")));
  }
}
