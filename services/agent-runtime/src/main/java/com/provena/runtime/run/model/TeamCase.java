package com.provena.runtime.run.model;

import java.util.List;
import java.util.UUID;

/**
 * The place of a run in a case on which several agents work and talk. The run ID is the one of the
 * first run of the case. Those who wait are all agents in the chain of questions that led here.
 */
public record TeamCase(UUID runId, TeamMessage.Kind kind, String from, List<String> waiting) {
  public TeamCase {
    waiting = waiting == null ? List.of() : List.copyOf(waiting);
  }
}
