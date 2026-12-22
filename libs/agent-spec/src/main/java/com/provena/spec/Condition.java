package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Chooses between two next steps. It is one comparison, or a list of which all or any must be true.
 */
public record Condition(
    @Nullable Object left,
    @Nullable Comparison is,
    @Nullable Object right,
    List<Condition> all,
    List<Condition> any) {

  public Condition {
    all = all == null ? List.of() : List.copyOf(all);
    any = any == null ? List.of() : List.copyOf(any);
  }

  /** How the two sides are compared. */
  public enum Comparison {
    @JsonProperty("equal")
    EQUAL,
    @JsonProperty("not_equal")
    NOT_EQUAL,
    @JsonProperty("more_than")
    MORE_THAN,
    @JsonProperty("less_than")
    LESS_THAN,
    @JsonProperty("contains")
    CONTAINS,
    @JsonProperty("is_empty")
    IS_EMPTY,
    @JsonProperty("is_not_empty")
    IS_NOT_EMPTY
  }
}
