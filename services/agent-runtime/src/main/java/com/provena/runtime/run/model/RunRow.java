package com.provena.runtime.run.model;

import com.provena.platform.security.Caller;
import com.provena.platform.storage.ContentRef;
import com.provena.spec.RunMode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A run as it is saved. */
public record RunRow(
    UUID runId,
    Instant createdAt,
    UUID agentId,
    int version,
    String agentName,
    RunMode mode,
    RunOrigin origin,
    Caller startedBy,
    boolean isForUser,
    RunStatus status,
    String title,
    ContentRef input,
    @Nullable ContentRef answer,
    @Nullable String reason,
    @Nullable UUID conversationId,
    @Nullable UUID parentRunId,
    @Nullable ReplyTo replyTo,
    long tokens,
    BigDecimal cost,
    String currency,
    @Nullable Instant finishedAt) {

  /** A new run, before its first step. */
  public static RunRow queued(RunPlan plan, RunOrigin origin, String agentName, String title) {
    return new RunRow(
        plan.runId(),
        Instant.now(),
        plan.agentId(),
        plan.version(),
        agentName,
        plan.mode(),
        origin,
        plan.caller(),
        plan.isForUser(),
        RunStatus.QUEUED,
        title,
        plan.input(),
        null,
        null,
        plan.conversationId(),
        plan.parent() == null ? null : plan.parent().runId(),
        plan.replyTo(),
        0,
        BigDecimal.ZERO,
        plan.budget().currency(),
        null);
  }
}
