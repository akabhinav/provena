package com.provena.spec.design;

import com.provena.spec.AgentSpec;
import com.provena.spec.FixedStep;
import com.provena.spec.SpecChange;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/** In a fixed workflow, every step can be reached, leads somewhere, and never loops. */
final class StepsMustConnect implements DesignRule {

  @Override
  public List<DesignProblem> check(AgentSpec spec, DesignFacts facts) {
    if (spec.steps().isEmpty()) {
      return List.of();
    }
    Map<String, FixedStep> steps = new LinkedHashMap<>();
    spec.steps().forEach(step -> steps.put(step.id(), step));

    List<DesignProblem> problems = new ArrayList<>(brokenLinks(spec, steps));
    Set<String> reached = new HashSet<>();
    if (loops(spec.steps().getFirst().id(), steps, new ArrayList<>(), reached)) {
      problems.add(
          DesignProblem.withoutFix("step-loop", "These steps go round in a circle.", "/steps"));
    }
    steps.keySet().stream()
        .filter(id -> !reached.contains(id))
        .forEach(id -> problems.add(unreachable(id, spec)));
    return problems;
  }

  private DesignProblem unreachable(String id, AgentSpec spec) {
    int index = spec.steps().stream().map(FixedStep::id).toList().indexOf(id);
    String path = "/steps/" + index;
    return new DesignProblem(
        "unreachable-step",
        "Nothing leads to the step " + id + ".",
        path,
        List.of(new SpecChange(SpecChange.Kind.REMOVE, path, null)));
  }

  private List<DesignProblem> brokenLinks(AgentSpec spec, Map<String, FixedStep> steps) {
    List<DesignProblem> problems = new ArrayList<>();
    for (int index = 0; index < spec.steps().size(); index++) {
      FixedStep step = spec.steps().get(index);
      for (String problem : problemsWith(step, spec, steps)) {
        problems.add(DesignProblem.withoutFix("broken-step", problem, "/steps/" + index));
      }
    }
    return problems;
  }

  private List<String> problemsWith(FixedStep step, AgentSpec spec, Map<String, FixedStep> steps) {
    List<String> problems = new ArrayList<>();
    boolean isDecision = step.kind() == FixedStep.Kind.DECISION;
    if (step.kind() != FixedStep.Kind.END && !steps.containsKey(step.next())) {
      problems.add("The step " + step.id() + " does not say what comes next.");
    }
    if (isDecision && (step.when() == null || !steps.containsKey(step.otherwise()))) {
      problems.add("The decision " + step.id() + " needs a condition and two next steps.");
    }
    if (step.kind() == FixedStep.Kind.TOOL && spec.grantFor(step.tool()).isEmpty()) {
      problems.add("The step " + step.id() + " uses a tool that this agent does not have.");
    }
    return problems;
  }

  private boolean loops(
      String id, Map<String, FixedStep> steps, List<String> path, Set<String> reached) {
    if (path.contains(id)) {
      return true;
    }
    if (!steps.containsKey(id)) {
      return false;
    }
    reached.add(id);
    List<String> longerPath = new ArrayList<>(path);
    longerPath.add(id);
    return nextOf(steps.get(id)).stream()
        .map(next -> loops(next, steps, longerPath, reached))
        .reduce(false, Boolean::logicalOr);
  }

  private List<String> nextOf(FixedStep step) {
    return Stream.of(step.next(), step.otherwise()).filter(next -> next != null).toList();
  }
}
