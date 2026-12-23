package com.provena.spec.design;

import com.provena.spec.AgentSpec;
import com.provena.spec.FixedStep;
import com.provena.spec.SpecChange;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** In a fixed workflow, every step can be reached, leads somewhere, and only a repeat goes back. */
final class StepsMustConnect implements DesignRule {

  @Override
  public List<DesignProblem> check(AgentSpec spec, DesignFacts facts) {
    if (spec.steps().isEmpty()) {
      return List.of();
    }
    StepMap map = new StepMap(spec.steps());
    List<DesignProblem> problems = new ArrayList<>();
    for (int index = 0; index < spec.steps().size(); index++) {
      for (String problem : brokenLinks(spec.steps().get(index), map)) {
        problems.add(DesignProblem.withoutFix("broken-step", problem, "/steps/" + index));
      }
    }
    if (map.hasLoop()) {
      problems.add(
          DesignProblem.withoutFix(
              "step-loop",
              "These steps go round in a circle. Use a repeat step to go back.",
              "/steps"));
    }
    Set<String> reached = map.reachedFrom(spec.steps().getFirst().id());
    for (int index = 0; index < spec.steps().size(); index++) {
      if (!reached.contains(spec.steps().get(index).id())) {
        problems.add(unreachable(spec.steps().get(index).id(), index));
      }
    }
    return problems;
  }

  private DesignProblem unreachable(String id, int index) {
    String path = "/steps/" + index;
    return new DesignProblem(
        "unreachable-step",
        "Nothing leads to the step " + id + ".",
        path,
        List.of(new SpecChange(SpecChange.Kind.REMOVE, path, null)));
  }

  private List<String> brokenLinks(FixedStep step, StepMap map) {
    List<String> problems = new ArrayList<>();
    if (step.kind() != FixedStep.Kind.END && !map.has(step.next())) {
      problems.add("The step " + step.id() + " does not say what comes next.");
    }
    if (step.kind() == FixedStep.Kind.DECISION
        && (step.when() == null || !map.has(step.otherwise()))) {
      problems.add("The decision " + step.id() + " needs a condition and two next steps.");
    }
    if (step.kind() == FixedStep.Kind.REPEAT) {
      problems.addAll(brokenRepeat(step, map));
    }
    if (step.onFailure() != null && !map.has(step.onFailure())) {
      problems.add("If " + step.id() + " fails, it leads to a step that does not exist.");
    }
    return problems;
  }

  private List<String> brokenRepeat(FixedStep step, StepMap map) {
    List<String> problems = new ArrayList<>();
    if (step.when() == null || !map.has(step.otherwise())) {
      problems.add(
          "The step "
              + step.id()
              + " needs a condition, and a step for the case that no round was good enough.");
    }
    if (!map.has(step.backTo()) || !map.canComeBefore(step.backTo(), step.id())) {
      problems.add("The step " + step.id() + " must go back to a step that comes before it.");
    }
    return problems;
  }
}
