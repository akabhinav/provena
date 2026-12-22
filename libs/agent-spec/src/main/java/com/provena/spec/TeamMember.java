package com.provena.spec;

import java.util.List;

/** An agent that a team's master may hand work to, and the tools it may use while doing so. */
public record TeamMember(String agent, String purpose, List<String> tools) {
  public TeamMember {
    tools = tools == null ? List.of() : List.copyOf(tools);
  }
}
