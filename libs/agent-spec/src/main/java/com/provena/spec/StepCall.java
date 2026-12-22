package com.provena.spec;

import java.util.Map;
import org.jspecify.annotations.Nullable;

/** One use of a tool, or one task for another agent, inside a step of a fixed workflow. */
public record StepCall(
    String name,
    @Nullable String tool,
    Map<String, Object> arguments,
    @Nullable String agent,
    @Nullable String prompt) {

  public StepCall {
    arguments = arguments == null ? Map.of() : arguments;
  }

  public boolean isForAgent() {
    return agent != null;
  }
}
