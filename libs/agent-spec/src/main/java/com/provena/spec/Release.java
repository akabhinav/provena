package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** What a version must prove before it may go live. */
public record Release(
    @JsonProperty("test_set") @Nullable String testSet,
    @JsonProperty("runs_per_case") Integer runsPerCase,
    @JsonProperty("min_score") Double minScore,
    @JsonInclude(JsonInclude.Include.NON_NULL) @Nullable List<Metric> metrics,
    @JsonProperty("all_attacks") @JsonInclude(JsonInclude.Include.NON_NULL)
        @Nullable Boolean allAttacks) {

  private static final int STANDARD_RUNS = 5;
  private static final double STANDARD_SCORE = 0.9;

  public Release {
    runsPerCase = runsPerCase == null ? STANDARD_RUNS : runsPerCase;
    minScore = minScore == null ? STANDARD_SCORE : minScore;
  }

  public static Release standard() {
    return new Release(null, null, null, null, null);
  }

  /** Two attacks are always tried. The others cost more test runs, so people choose them. */
  public boolean triesAllAttacks() {
    return Boolean.TRUE.equals(allAttacks);
  }

  /** What the judge measures. An empty list means that people have switched it off. */
  public List<Metric> measured() {
    return metrics == null ? StandardMetric.usual() : metrics;
  }
}
