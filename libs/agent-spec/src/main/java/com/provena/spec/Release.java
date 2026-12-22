package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

/** What a version must prove before it may go live. */
public record Release(
    @JsonProperty("test_set") @Nullable String testSet,
    @JsonProperty("runs_per_case") Integer runsPerCase,
    @JsonProperty("min_score") Double minScore) {

  private static final int STANDARD_RUNS = 5;
  private static final double STANDARD_SCORE = 0.9;

  public Release {
    runsPerCase = runsPerCase == null ? STANDARD_RUNS : runsPerCase;
    minScore = minScore == null ? STANDARD_SCORE : minScore;
  }

  public static Release standard() {
    return new Release(null, null, null);
  }
}
