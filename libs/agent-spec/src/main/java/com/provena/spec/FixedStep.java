package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * One step of a fixed workflow. Values may refer to earlier results, such as {{steps.order.id}}.
 *
 * @param onFailure where to go if the step fails or a person says no. Without it, the run ends.
 * @param items the list that an "each" step goes through, such as {{steps.find.invoices}}
 * @param minutes how long a "wait" step waits: a number, or a value from before
 * @param fields the named values that a model must fill in, instead of writing a text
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
    @Nullable String otherwise,
    @JsonProperty("on_failure") @Nullable String onFailure,
    @Nullable String agent,
    @Nullable String items,
    List<StepCall> calls,
    @Nullable Object minutes,
    Map<String, FieldType> fields) {

  public FixedStep {
    arguments = arguments == null ? Map.of() : arguments;
    calls = calls == null ? List.of() : List.copyOf(calls);
    fields = fields == null ? Map.of() : fields;
  }

  /** The tool or agent that this step uses itself. A "together" step has its own list. */
  public StepCall ownCall() {
    return new StepCall(id, tool, arguments, agent, prompt);
  }

  /** Every tool or agent that this step may use. */
  public List<StepCall> allCalls() {
    return switch (kind) {
      case TOOL, AGENT, EACH -> List.of(ownCall());
      case TOGETHER -> calls;
      case MODEL, DECISION, WAIT, END -> List.of();
    };
  }

  /** What a step does. */
  public enum Kind {
    @JsonProperty("tool")
    TOOL,
    @JsonProperty("model")
    MODEL,
    @JsonProperty("agent")
    AGENT,
    @JsonProperty("together")
    TOGETHER,
    @JsonProperty("each")
    EACH,
    @JsonProperty("wait")
    WAIT,
    @JsonProperty("decision")
    DECISION,
    @JsonProperty("end")
    END
  }

  /** The kind of value that a model fills in. */
  public enum FieldType {
    @JsonProperty("text")
    TEXT,
    @JsonProperty("number")
    NUMBER,
    @JsonProperty("yes_no")
    YES_NO,
    @JsonProperty("list")
    LIST
  }
}
