package com.provena.runtime.run.model;

import com.provena.spec.RunMode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One line in the list of runs. */
public record RunSummary(
    UUID runId,
    UUID agentId,
    String agentName,
    int version,
    RunMode mode,
    RunOrigin origin,
    RunStatus status,
    String title,
    @Nullable String reason,
    @Nullable UUID conversationId,
    @Nullable UUID parentRunId,
    long tokens,
    BigDecimal cost,
    String currency,
    Instant createdAt,
    @Nullable Instant finishedAt) {

  public static RunSummary of(RunRow run) {
    return new RunSummary(
        run.runId(),
        run.agentId(),
        run.agentName(),
        run.version(),
        run.mode(),
        run.origin(),
        run.status(),
        run.title(),
        run.reason(),
        run.conversationId(),
        run.parentRunId(),
        run.tokens(),
        run.cost(),
        run.currency(),
        run.createdAt(),
        run.finishedAt());
  }
}
