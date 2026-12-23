package com.provena.spec.design;

import com.provena.spec.AgentSpec;
import com.provena.spec.TeamMember;
import java.util.ArrayList;
import java.util.List;

/** Members of a team may only talk to other members of the same team. */
final class TalkPartnersMustExist implements DesignRule {

  @Override
  public List<DesignProblem> check(AgentSpec spec, DesignFacts facts) {
    List<DesignProblem> problems = new ArrayList<>();
    for (int index = 0; index < spec.team().size(); index++) {
      TeamMember member = spec.team().get(index);
      String path = "/team/" + index + "/talks_to";
      member.talksTo().stream()
          .filter(partner -> partner.equals(member.agent()) || spec.member(partner).isEmpty())
          .map(partner ->
              DesignProblem.withoutFix(
                  "talk-partner-missing",
                  member.agent() + " cannot talk to " + partner + ". Choose another team member.",
                  path))
          .forEach(problems::add);
    }
    return problems;
  }
}
