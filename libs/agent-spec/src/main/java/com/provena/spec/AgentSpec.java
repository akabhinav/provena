package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** One version of an agent: what it does, what it may touch, and when it must stop. */
public record AgentSpec(
    String id,
    String name,
    AgentType type,
    String role,
    ModelChoice model,
    List<String> knowledge,
    List<ToolGrant> tools,
    Guardrails guardrails,
    Limits limits,
    Release release,
    Rollout rollout,
    List<TeamMember> team,
    List<FixedStep> steps,
    @Nullable Watch watch,
    @Nullable SandboxNeeds sandbox,
    @JsonInclude(JsonInclude.Include.NON_NULL) @Nullable Memory memory,
    @JsonInclude(JsonInclude.Include.NON_EMPTY) List<Skill> skills) {

  /** Fills optional parts, so readers of a spec never meet a null list. */
  public AgentSpec {
    knowledge = knowledge == null ? List.of() : List.copyOf(knowledge);
    tools = tools == null ? List.of() : List.copyOf(tools);
    guardrails = guardrails == null ? new Guardrails(List.of(), List.of()) : guardrails;
    release = release == null ? Release.standard() : release;
    rollout = rollout == null ? new Rollout(RunMode.SUGGEST) : rollout;
    team = team == null ? List.of() : List.copyOf(team);
    steps = steps == null ? List.of() : List.copyOf(steps);
    skills = skills == null ? List.of() : List.copyOf(skills);
  }

  public Optional<ToolGrant> grantFor(String toolName) {
    return tools.stream().filter(grant -> grant.name().equals(toolName)).findFirst();
  }

  /** Models change the case of names now and then, so that is forgiven. */
  public Optional<Skill> skill(String skillName) {
    return skills.stream().filter(skill -> skill.name().equalsIgnoreCase(skillName)).findFirst();
  }

  public Optional<TeamMember> member(String agent) {
    return team.stream().filter(member -> member.agent().equals(agent)).findFirst();
  }

  /** True if the members of this team may talk to each other, and not only to their master. */
  public boolean hasTalkingTeam() {
    return team.stream().anyMatch(member -> !member.talksTo().isEmpty());
  }
}
