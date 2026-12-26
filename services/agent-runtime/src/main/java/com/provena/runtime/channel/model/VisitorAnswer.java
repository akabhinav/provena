package com.provena.runtime.channel.model;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** All that a stranger may see of a run: no steps, no tools and no reasons. */
public record VisitorAnswer(UUID runId, State state, @Nullable String text) {

  /** What the visitor waits for. */
  public enum State {
    WORKING,
    ASKING_A_PERSON,
    ANSWERED,
    NO_ANSWER
  }
}
