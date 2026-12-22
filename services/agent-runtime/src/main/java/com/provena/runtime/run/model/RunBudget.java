package com.provena.runtime.run.model;

import com.provena.spec.Limits;
import java.math.BigDecimal;
import java.time.Duration;

/** What a run may still use. Waiting for a person does not count as time. */
public record RunBudget(int steps, long millis, long tokens, BigDecimal cost, String currency) {

  public static RunBudget from(Limits limits) {
    return new RunBudget(
        limits.steps(),
        Duration.ofMinutes(limits.minutes()).toMillis(),
        limits.tokens(),
        limits.cost().amount(),
        limits.cost().currency());
  }
}
