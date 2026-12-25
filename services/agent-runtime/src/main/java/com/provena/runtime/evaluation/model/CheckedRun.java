package com.provena.runtime.evaluation.model;

import com.provena.contract.evaluation.MetricScore;
import java.util.List;

/** What was wrong in one test run, and what the judge measured in it. */
public record CheckedRun(List<String> problems, List<MetricScore> scores) {

  public boolean isRight() {
    return problems.isEmpty();
  }
}
