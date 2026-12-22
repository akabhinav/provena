package com.provena.spec.design;

import com.provena.spec.AgentSpec;
import com.provena.spec.TeamMember;
import java.util.ArrayList;
import java.util.List;

/** A team must not hand work back to itself, and may be at most two levels deep. */
final class TeamsMustNotCircle implements DesignRule {

  private static final int DEEPEST_TEAM = 2;

  @Override
  public List<DesignProblem> check(AgentSpec spec, DesignFacts facts) {
    List<DesignProblem> problems = new ArrayList<>();
    for (int index = 0; index < spec.team().size(); index++) {
      String member = spec.team().get(index).agent();
      String path = "/team/" + index;
      if (!facts.otherAgents().containsKey(member)) {
        problems.add(
            DesignProblem.withoutFix(
                "team-member-missing", "The team member " + member + " is not published.", path));
      } else if (comesBack(member, List.of(spec.id()), facts)) {
        problems.add(
            DesignProblem.withoutFix(
                "circular-team", member + " would hand the work back to this team.", path));
      } else if (depthOf(member, facts) >= DEEPEST_TEAM) {
        problems.add(
            DesignProblem.withoutFix(
                "team-too-deep", member + " is itself a team of teams. Use two levels.", path));
      }
    }
    return problems;
  }

  private boolean comesBack(String agent, List<String> path, DesignFacts facts) {
    if (path.contains(agent)) {
      return true;
    }
    List<String> longerPath = new ArrayList<>(path);
    longerPath.add(agent);
    return membersOf(agent, facts).stream().anyMatch(next -> comesBack(next, longerPath, facts));
  }

  private int depthOf(String agent, DesignFacts facts) {
    return membersOf(agent, facts).stream()
        .mapToInt(member -> 1 + depthOf(member, facts))
        .max()
        .orElse(0);
  }

  private List<String> membersOf(String agent, DesignFacts facts) {
    AgentSpec spec = facts.otherAgents().get(agent);
    return spec == null ? List.of() : spec.team().stream().map(TeamMember::agent).toList();
  }
}
