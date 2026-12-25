package com.provena.contract.knowledge;

import java.util.List;
import org.jspecify.annotations.Nullable;

/** The points for each metric, with a reason for each. */
public record ScoreAnswer(List<Points> scores) {

  /** From 0 to 10 points, or null if the metric does not fit this run. */
  public record Points(String name, @Nullable Integer points, String reason) {}
}
