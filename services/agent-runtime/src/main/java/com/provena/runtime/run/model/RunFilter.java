package com.provena.runtime.run.model;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Which runs to show. Empty parts are not used. */
public record RunFilter(
    @Nullable UUID agentId,
    @Nullable RunStatus status,
    @Nullable UUID conversationId,
    @Nullable String startedBy,
    @Nullable Instant before,
    @Nullable Integer limit) {

  private static final int USUAL_ROWS = 50;

  public RunFilter {
    limit = limit == null ? USUAL_ROWS : limit;
  }
}
