package com.provena.contract.evaluation;

import org.jspecify.annotations.Nullable;

/**
 * How well one run, or all runs of a case, did in one metric.
 *
 * @param score from 0 to 1
 * @param minScore what a version needs, or null if people only watch this metric
 */
public record MetricScore(String metric, double score, @Nullable Double minScore, String reason) {

  /** The judge gives whole points out of ten, so a tiny rounding error must not decide. */
  private static final double ROUNDING = 1e-9;

  public boolean reachesGoal() {
    return minScore == null || score + ROUNDING >= minScore;
  }
}
