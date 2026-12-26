package com.provena.spec.design;

import com.provena.spec.AgentSpec;
import com.provena.spec.AgentType;
import com.provena.spec.Skill;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** An agent picks a skill by its name, and only an agent that chooses its own way can pick one. */
final class SkillsMustBeOfUse implements DesignRule {

  private static final Set<AgentType> FOLLOW_A_FIXED_WAY =
      Set.of(AgentType.WORKFLOW, AgentType.CUSTOM);

  @Override
  public List<DesignProblem> check(AgentSpec spec, DesignFacts facts) {
    if (!spec.skills().isEmpty() && FOLLOW_A_FIXED_WAY.contains(spec.type())) {
      return List.of(
          DesignProblem.withoutFix(
              "skill-without-use",
              "This type of agent follows a fixed way and cannot read skills. Give them to an agent"
                  + " that does one of its steps.",
              "/skills/0"));
    }
    List<DesignProblem> problems = new ArrayList<>();
    Set<String> names = new HashSet<>();
    for (int index = 0; index < spec.skills().size(); index++) {
      Skill skill = spec.skills().get(index);
      if (!names.add(skill.name().toLowerCase(Locale.ROOT))) {
        problems.add(
            DesignProblem.withoutFix(
                "two-skills-one-name",
                "Two skills have the name \"" + skill.name() + "\".",
                "/skills/" + index));
      }
    }
    return problems;
  }
}
