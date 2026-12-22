package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * One step of a fixed workflow. Values may refer to earlier results, such as {{steps.order.id}}.
 */
public record FixedStep(
    String id,
    Kind kind,
    @Nullable String title,
    @Nullable String tool,
    Map<String, Object> arguments,
    @Nullable String prompt,
    @Nullable Condition when,
    @Nullable String answer,
    @Nullable String next,
    @Nullable String otherwise) {

  public FixedStep {
    arguments = arguments == null ? Map.of() : arguments;
  }

  /** What a step does. */
  public enum Kind {
    @JsonProperty("tool")
    TOOL,
    @JsonProperty("model")
    MODEL,
    @JsonProperty("decision")
    DECISION,
    @JsonProperty("end")
    END
  }

  /** A comparison that chooses between two next steps. */
  public record Condition(Object left, Comparison is, Object right) {}

  /** How the two sides of a condition are compared. */
  public enum Comparison {
    @JsonProperty("equal")
    EQUAL,
    @JsonProperty("not_equal")
    NOT_EQUAL,
    @JsonProperty("more_than")
    MORE_THAN,
    @JsonProperty("less_than")
    LESS_THAN
  }
}
