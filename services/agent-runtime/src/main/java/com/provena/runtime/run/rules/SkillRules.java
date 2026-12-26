package com.provena.runtime.run.rules;

import com.provena.contract.completion.ToolOffer;
import com.provena.spec.AgentSpec;
import com.provena.spec.Skill;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Shows an agent which skills it has. It reads the text of one only when the work needs it. */
public final class SkillRules {

  public static final String READ = "skill.read";

  private SkillRules() {}

  public static String list(List<Skill> skills) {
    return "\nYour skills. Before you do work that one of them is for, read it with "
        + READ
        + ":\n"
        + skills.stream()
            .map(skill -> "- " + skill.name() + ": " + skill.when() + "\n")
            .collect(Collectors.joining());
  }

  public static ToolOffer offer(AgentSpec spec) {
    List<String> names = spec.skills().stream().map(Skill::name).toList();
    return new ToolOffer(
        READ,
        "Reads one of your skills: how to do one kind of work.",
        Map.of(
            "type", "object",
            "properties", Map.of("name", Map.of("type", "string", "enum", names)),
            "required", List.of("name")));
  }
}
