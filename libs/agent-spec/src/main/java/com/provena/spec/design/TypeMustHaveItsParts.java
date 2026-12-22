package com.provena.spec.design;

import com.provena.spec.AgentSpec;
import java.util.List;

/** Each type of agent needs its own part of the spec. */
final class TypeMustHaveItsParts implements DesignRule {

  @Override
  public List<DesignProblem> check(AgentSpec spec, DesignFacts facts) {
    return switch (spec.type()) {
      case WORKFLOW -> require(!spec.steps().isEmpty(), "A workflow needs steps.", "/steps");
      case TEAM -> require(!spec.team().isEmpty(), "A team needs members.", "/team");
      case WATCHER -> require(spec.watch() != null, "A watcher needs a schedule.", "/watch");
      case BROWSER -> require(hasSites(spec), "Name the sites it may open.", "/sandbox");
      case CUSTOM -> require(hasImage(spec), "Name its container image.", "/sandbox/image");
      case TASK, ASSISTANT, CODE -> List.of();
    };
  }

  private boolean hasSites(AgentSpec spec) {
    return spec.sandbox() != null && !spec.sandbox().allowedSites().isEmpty();
  }

  private boolean hasImage(AgentSpec spec) {
    return spec.sandbox() != null && spec.sandbox().image() != null;
  }

  private List<DesignProblem> require(boolean present, String message, String path) {
    return present ? List.of() : List.of(DesignProblem.withoutFix("missing-part", message, path));
  }
}
