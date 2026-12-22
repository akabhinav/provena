package com.provena.spec.design;

import com.provena.spec.AgentSpec;
import com.provena.spec.TeamMember;
import java.util.ArrayList;
import java.util.List;

/** A master may only lend tools that the member already has. */
final class TeamToolsMustFit implements DesignRule {

  @Override
  public List<DesignProblem> check(AgentSpec spec, DesignFacts facts) {
    List<DesignProblem> problems = new ArrayList<>();
    for (int index = 0; index < spec.team().size(); index++) {
      TeamMember member = spec.team().get(index);
      AgentSpec memberSpec = facts.otherAgents().get(member.agent());
      if (memberSpec != null) {
        problems.addAll(extraTools(member, memberSpec, index));
      }
    }
    return problems;
  }

  private List<DesignProblem> extraTools(TeamMember member, AgentSpec memberSpec, int index) {
    return member.tools().stream()
        .filter(tool -> memberSpec.grantFor(tool).isEmpty())
        .map(tool ->
            DesignProblem.withoutFix(
                "tool-not-shared",
                member.agent() + " does not have the tool " + tool + ".",
                "/team/" + index + "/tools"))
        .toList();
  }
}
