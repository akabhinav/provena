package com.provena.spec.design;

import com.provena.spec.AgentSpec;
import com.provena.spec.Condition;
import com.provena.spec.FixedStep;
import com.provena.spec.StepCall;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** Every step of a fixed workflow has what it needs, and only uses what the workflow was given. */
final class StepsMustBeComplete implements DesignRule {

  private static final String SEARCH = "knowledge.search";
  private static final Set<String> MEMORY = Set.of("memory.search", "memory.save");
  private static final int MOST_AGENTS_AT_ONCE = 5;

  @Override
  public List<DesignProblem> check(AgentSpec spec, DesignFacts facts) {
    List<DesignProblem> problems = new ArrayList<>();
    List<String> ids = spec.steps().stream().map(FixedStep::id).toList();
    for (int index = 0; index < spec.steps().size(); index++) {
      FixedStep step = spec.steps().get(index);
      List<String> found = new ArrayList<>(missingParts(step));
      step.allCalls().forEach(call -> addIfAny(found, problemWith(call, step, spec)));
      if (ids.indexOf(step.id()) != index) {
        found.add("Two steps have the short name " + step.id() + ".");
      }
      for (String problem : found) {
        problems.add(DesignProblem.withoutFix("broken-step", problem, "/steps/" + index));
      }
    }
    return problems;
  }

  private List<String> missingParts(FixedStep step) {
    return switch (step.kind()) {
      case EACH ->
          unless(step.items() != null, "The step " + step.id() + " does not say which list.");
      case WAIT ->
          unless(step.minutes() != null, "The step " + step.id() + " does not say how long.");
      case MODEL ->
          unless(step.prompt() != null, "The step " + step.id() + " does not say what to write.");
      case DECISION, REPEAT ->
          unless(
              step.when() == null || isComplete(step.when()),
              "A comparison of " + step.id() + " is not complete.");
      case TOGETHER -> problemsTogether(step);
      case VOTE -> problemsOfVote(step);
      case TOOL, AGENT, END -> List.of();
    };
  }

  private List<String> problemsTogether(FixedStep step) {
    long names = step.calls().stream().map(StepCall::name).distinct().count();
    long agents = step.calls().stream().filter(StepCall::isForAgent).count();
    List<String> problems = new ArrayList<>();
    problems.addAll(
        unless(!step.calls().isEmpty(), "The step " + step.id() + " has nothing to do."));
    problems.addAll(
        unless(names == step.calls().size(), "Two parts of " + step.id() + " have the same name."));
    problems.addAll(
        unless(
            agents <= MOST_AGENTS_AT_ONCE,
            "At most " + MOST_AGENTS_AT_ONCE + " agents can work at once in " + step.id() + "."));
    return problems;
  }

  private List<String> problemsOfVote(FixedStep step) {
    String name = "The vote " + step.id();
    List<String> problems = new ArrayList<>(problemsTogether(step));
    problems.addAll(unless(step.prompt() != null, name + " has no question."));
    problems.addAll(unless(step.choices().size() > 1, name + " needs two choices or more."));
    problems.addAll(unless(step.calls().size() > 1, name + " needs two agents or more."));
    problems.addAll(
        unless(step.votesNeeded() <= step.calls().size(), name + " needs more votes than it has."));
    return problems;
  }

  private @Nullable String problemWith(StepCall call, FixedStep step, AgentSpec spec) {
    boolean isVote = step.kind() == FixedStep.Kind.VOTE;
    if (step.kind() == FixedStep.Kind.AGENT || isVote || call.isForAgent()) {
      boolean isMember =
          spec.team().stream().anyMatch(member -> member.agent().equals(call.agent()));
      if (!isMember) {
        return "The step "
            + step.id()
            + " hands work to an agent that this workflow does not have.";
      }
      return call.prompt() == null && !isVote
          ? "The step " + step.id() + " does not say what the agent should do."
          : null;
    }
    boolean canSearch = SEARCH.equals(call.tool()) && !spec.knowledge().isEmpty();
    boolean canRemember = MEMORY.contains(call.tool()) && spec.memory() != null;
    return canSearch || canRemember || spec.grantFor(call.tool()).isPresent()
        ? null
        : "The step " + step.id() + " uses a tool that this agent does not have.";
  }

  private boolean isComplete(Condition condition) {
    if (!condition.all().isEmpty() || !condition.any().isEmpty()) {
      return condition.all().stream().allMatch(this::isComplete)
          && condition.any().stream().allMatch(this::isComplete);
    }
    if (condition.left() == null || condition.is() == null) {
      return false;
    }
    boolean needsOneSide =
        condition.is() == Condition.Comparison.IS_EMPTY
            || condition.is() == Condition.Comparison.IS_NOT_EMPTY;
    return needsOneSide || condition.right() != null;
  }

  private static List<String> unless(boolean isFine, String problem) {
    return isFine ? List.of() : List.of(problem);
  }

  private static void addIfAny(List<String> problems, @Nullable String problem) {
    if (problem != null) {
      problems.add(problem);
    }
  }
}
