package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * An agent that a team's master may hand work to, the tools it may use while doing so, and the
 * other members that it may talk to.
 */
public record TeamMember(
    String agent,
    String purpose,
    List<String> tools,
    @JsonProperty("talks_to") @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> talksTo) {
  public TeamMember {
    tools = tools == null ? List.of() : List.copyOf(tools);
    talksTo = talksTo == null ? List.of() : List.copyOf(talksTo);
  }
}
