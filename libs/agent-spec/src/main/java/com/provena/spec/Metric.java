package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

/**
 * Something that an AI judge measures in each run, from 0 to 1.
 *
 * @param name the key of a standard metric, or the name of an own one
 * @param rule what is measured, in the words of the company. Standard metrics bring their own
 * @param minScore a version with a lower score is not published. Without it, people only watch
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Metric(
    String name, @Nullable String rule, @JsonProperty("min_score") @Nullable Double minScore) {

  /** The words for the judge, or null if nobody has said what this measures. */
  public @Nullable String question() {
    return rule != null ? rule : StandardMetric.find(name).map(StandardMetric::rule).orElse(null);
  }
}
