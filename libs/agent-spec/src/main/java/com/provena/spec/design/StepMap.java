package com.provena.spec.design;

import com.provena.spec.FixedStep;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * Which step leads to which. The way back of a "repeat" step is not one of these lines, because it
 * has an end of its own. It visits each step once, so sixty joined branches stay quick.
 */
public final class StepMap {

  private final Map<String, FixedStep> steps = new LinkedHashMap<>();
  private final Map<String, Set<String>> reached = new HashMap<>();

  public StepMap(List<FixedStep> all) {
    all.forEach(step -> steps.put(step.id(), step));
  }

  boolean has(@Nullable String id) {
    return id != null && steps.containsKey(id);
  }

  boolean hasLoop() {
    return steps.keySet().stream().anyMatch(id -> canComeBefore(id, id));
  }

  /** True if a run can pass the first step and later arrive at the second one. */
  public boolean canComeBefore(String first, String second) {
    return has(first)
        && nextOf(steps.get(first)).stream().anyMatch(next -> reachedFrom(next).contains(second));
  }

  /** True if a "repeat" step can lead from the first step back to a place before the second one. */
  public boolean canComeInAnEarlierRound(String first, String second) {
    return has(first)
        && steps.values().stream()
            .filter(step -> has(step.backTo()))
            .anyMatch(step ->
                reachedFrom(first).contains(step.id())
                    && reachedFrom(step.backTo()).contains(second));
  }

  /** The step itself and everything after it. */
  Set<String> reachedFrom(String start) {
    return reached.computeIfAbsent(start, this::walk);
  }

  private Set<String> walk(String start) {
    Set<String> found = new HashSet<>();
    Deque<String> open = new ArrayDeque<>(List.of(start));
    while (!open.isEmpty()) {
      String id = open.pop();
      if (found.add(id)) {
        nextOf(steps.get(id)).forEach(open::push);
      }
    }
    return found;
  }

  private List<String> nextOf(FixedStep step) {
    return Stream.of(step.next(), step.otherwise(), step.onFailure())
        .filter(Objects::nonNull)
        .filter(steps::containsKey)
        .toList();
  }
}
