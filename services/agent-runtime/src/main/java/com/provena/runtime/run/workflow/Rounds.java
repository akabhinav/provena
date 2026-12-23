package com.provena.runtime.run.workflow;

import com.provena.runtime.run.rules.ConditionRules;
import com.provena.spec.FixedStep;
import com.provena.spec.design.StepMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/** Counts the rounds of the "repeat" steps of one run, and decides when to stop going back. */
final class Rounds {

  private final List<FixedStep> steps;
  private final StepMap map;
  private final Map<String, Integer> finished = new HashMap<>();

  Rounds(List<FixedStep> steps) {
    this.steps = steps;
    this.map = new StepMap(steps);
  }

  /** Ends a round of this step, and says where the run goes on. */
  Turn next(FixedStep step, Map<String, Object> known) {
    int round = finished.merge(step.id(), 1, Integer::sum);
    boolean isGood = ConditionRules.isTrue(step.when(), known);
    boolean goesBack = !isGood && round < step.mostRounds();
    if (goesBack) {
      // A smaller circle inside this one starts from the beginning again.
      steps.stream().filter(other -> isInside(other, step)).forEach(this::forget);
    } else {
      forget(step);
    }
    String next = isGood ? step.next() : goesBack ? step.backTo() : step.otherwise();
    return new Turn(next, Map.of("round", round, "is_good", isGood));
  }

  /** The steps without a result that this step may still name, because a later round has them. */
  Set<String> stillToCome(FixedStep step, Map<String, Object> results) {
    return steps.stream()
        .map(FixedStep::id)
        .filter(id -> !results.containsKey(id) && map.canComeInAnEarlierRound(id, step.id()))
        .collect(Collectors.toUnmodifiableSet());
  }

  private boolean isInside(FixedStep other, FixedStep step) {
    return other.kind() == FixedStep.Kind.REPEAT
        && !other.id().equals(step.id())
        && map.canComeInAnEarlierRound(step.id(), other.id())
        && map.canComeBefore(other.id(), step.id());
  }

  private void forget(FixedStep step) {
    finished.remove(step.id());
  }

  /** Where the run goes on, and what later steps may read about the rounds. */
  record Turn(@Nullable String next, Map<String, Object> result) {}
}
