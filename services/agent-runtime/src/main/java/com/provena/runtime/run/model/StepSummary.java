package com.provena.runtime.run.model;

import java.math.BigDecimal;
import java.time.Instant;

/** One line in the timeline of a run. */
public record StepSummary(
    String key,
    StepKind kind,
    String title,
    String status,
    long tokens,
    BigDecimal cost,
    long millis,
    Instant createdAt) {

  /** What happened in the step. */
  public enum StepKind {
    MODEL,
    TOOL,
    SEARCH,
    PERSON,
    TEAM,
    QUESTION,
    NOTE,
    MEMORY,
    SKILL,
    CUSTOM,
    WAIT
  }
}
