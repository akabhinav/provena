package com.provena.runtime.run.rules;

import com.provena.runtime.run.model.RunBudget;
import com.provena.runtime.run.model.RunProgress;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

/** Decides when a run must stop. */
public final class LimitRules {

  private static final int MOST_SAME_CALLS = 3;

  private LimitRules() {}

  /** Returns the reason in plain words, or nothing if the run may go on. */
  public static Optional<String> reached(RunProgress progress, RunBudget budget, long now) {
    long worked = now - progress.startedAt() - progress.waitedMillis();
    if (progress.steps() >= budget.steps()) {
      return Optional.of("The agent reached its limit of " + budget.steps() + " steps");
    }
    if (worked >= budget.millis()) {
      return Optional.of("The agent reached its time limit");
    }
    if (progress.tokens() >= budget.tokens()) {
      return Optional.of("The agent reached its limit of " + budget.tokens() + " tokens");
    }
    if (progress.cost().compareTo(budget.cost()) >= 0) {
      return Optional.of(
          "The agent reached its cost limit of "
              + budget.cost().toPlainString()
              + " "
              + budget.currency());
    }
    return Optional.empty();
  }

  public static boolean isGoingInCircles(RunProgress progress) {
    return progress.sameCalls().values().stream().anyMatch(count -> count >= MOST_SAME_CALLS);
  }

  /** Each part of a team's work gets an equal share, and one share stays with the master. */
  public static RunBudget share(RunProgress progress, RunBudget budget, int parts) {
    int shares = parts + 1;
    BigDecimal costLeft = budget.cost().subtract(progress.cost()).max(BigDecimal.ZERO);
    return new RunBudget(
        Math.max(1, budget.steps() - progress.steps()),
        budget.millis(),
        Math.max(0, budget.tokens() - progress.tokens()) / shares,
        costLeft.divide(BigDecimal.valueOf(shares), 6, RoundingMode.DOWN),
        budget.currency());
  }
}
