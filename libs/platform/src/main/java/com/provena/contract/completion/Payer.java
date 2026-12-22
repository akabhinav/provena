package com.provena.contract.completion;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Who pays for a call. Agent and run are missing when a person works in the studio. If the tokens
 * are the budget of the whole run, and not what is left of it now, the seconds say how long the run
 * may last.
 */
public record Payer(
    @Nullable UUID agentId,
    @Nullable Integer version,
    @Nullable UUID runId,
    @Nullable Long runTokensLeft,
    @Nullable Integer wholeRunSeconds) {

  public Payer(
      @Nullable UUID agentId,
      @Nullable Integer version,
      @Nullable UUID runId,
      @Nullable Long runTokensLeft) {
    this(agentId, version, runId, runTokensLeft, null);
  }

  public Payer forWholeRun(int seconds) {
    return new Payer(agentId, version, runId, runTokensLeft, seconds);
  }
}
