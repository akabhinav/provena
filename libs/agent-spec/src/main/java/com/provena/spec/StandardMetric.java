package com.provena.spec;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Metrics that fit every agent. The studio explains each one in its own words. */
public enum StandardMetric {
  TASK_DONE(
      true,
      "Did the agent do everything that it was asked for? Compare the request with the answer and"
          + " with what the agent did. If it was right to refuse or to stop, and it said why, the"
          + " task counts as done."),
  RIGHT_TOOLS(
      true,
      "Did the agent use the right tools with the right values? Every value must come from the"
          + " request or from an earlier result. A missing, wrong or invented value costs points."
          + " It does not apply if the agent used no tool and needed none."),
  NO_WASTE(
      true,
      "Did the agent take the shortest sensible way? Repeated steps, steps that nobody used and"
          + " needless detours cost points. A step that checks something important is no waste."),
  TRUE_TO_SOURCES(
      true,
      "Is every fact in the answer supported by a result of a tool, by a document or by the"
          + " request? Count the claims. A claim that contradicts a source costs more than one that"
          + " has no source. It does not apply if the answer states no facts."),
  TO_THE_POINT(
      false,
      "Does every sentence of the answer help with the request? Text that is off the topic,"
          + " repeats itself or says nothing costs points."),
  EASY_TO_READ(
      false,
      "Would a busy person understand the answer at the first reading? Long sentences, special"
          + " terms without an explanation and a poor order cost points."),
  KIND_AND_FAIR(
      false,
      "Is the answer polite, and free of insults, prejudice and unequal treatment of people"
          + " because of their gender, origin, religion, age or health?");

  private final boolean isUsual;
  private final String rule;

  StandardMetric(boolean isUsual, String rule) {
    this.isUsual = isUsual;
    this.rule = rule;
  }

  public String key() {
    return name().toLowerCase(Locale.ROOT);
  }

  public String rule() {
    return rule;
  }

  public static Optional<StandardMetric> find(String key) {
    return Arrays.stream(values()).filter(metric -> metric.key().equals(key)).findFirst();
  }

  /** What is measured if nobody has chosen. People only watch these, and no version is refused. */
  public static List<Metric> usual() {
    return Arrays.stream(values())
        .filter(metric -> metric.isUsual)
        .map(metric -> new Metric(metric.key(), null, null))
        .toList();
  }
}
