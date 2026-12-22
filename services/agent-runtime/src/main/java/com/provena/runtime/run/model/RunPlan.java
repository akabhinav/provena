package com.provena.runtime.run.model;

import com.provena.contract.tool.RunContext;
import com.provena.platform.security.Caller;
import com.provena.platform.storage.ContentRef;
import com.provena.spec.RunMode;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Everything a workflow needs to know about its run. Content is referred to, never included. */
public record RunPlan(
    Caller caller,
    UUID runId,
    UUID agentId,
    int version,
    RunMode mode,
    boolean isForUser,
    ContentRef input,
    RunBudget budget,
    @Nullable UUID conversationId,
    @Nullable ReplyTo replyTo,
    @Nullable Parent parent,
    @Nullable Rehearsal rehearsal,
    @Nullable RunProgress progress) {

  /** The master agent that this run works for. */
  public record Parent(UUID runId, UUID agentId, int version, int depth) {}

  /** The prepared answers of a test case. The attempt tells the repeated runs of a case apart. */
  public record Rehearsal(ContentRef toolAnswers, boolean isApproved, int attempt) {}

  public UUID tenantId() {
    return caller.tenantId();
  }

  public boolean isTest() {
    return mode == RunMode.TEST;
  }

  public int depth() {
    return parent == null ? 0 : parent.depth();
  }

  public RunContext context() {
    return new RunContext(
        runId,
        agentId,
        version,
        mode,
        isForUser,
        parent == null ? null : parent.agentId(),
        parent == null ? null : parent.version());
  }

  public RunPlan continueFrom(RunProgress newProgress) {
    return new RunPlan(
        caller,
        runId,
        agentId,
        version,
        mode,
        isForUser,
        input,
        budget,
        conversationId,
        replyTo,
        parent,
        rehearsal,
        newProgress);
  }
}
