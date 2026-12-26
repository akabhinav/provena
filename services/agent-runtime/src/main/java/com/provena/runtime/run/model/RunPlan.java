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

  /** The IDs of strangers on a website start like this. */
  public static final String VISITOR = "visitor:";

  /**
   * The run that waits for this one, and the master agent that lends it tools. In a team that talks
   * it also has a place in the case that they all work on.
   */
  public record Parent(
      UUID runId, UUID agentId, int version, int depth, @Nullable TeamCase teamCase) {}

  /** The prepared answers of a test case. The attempt tells the repeated runs of a case apart. */
  public record Rehearsal(ContentRef toolAnswers, boolean isApproved, int attempt) {

    /** No attempt of a test has this number. They count from zero. */
    private static final int TRYING_OUT = -1;

    /** A person tries a draft. Nothing is prepared, so a model plays the apps. */
    public static Rehearsal tryingOut(ContentRef noAnswers) {
      return new Rehearsal(noAnswers, true, TRYING_OUT);
    }

    public boolean playsApps() {
      return attempt == TRYING_OUT;
    }
  }

  public UUID tenantId() {
    return caller.tenantId();
  }

  public boolean isTest() {
    return mode == RunMode.TEST;
  }

  public boolean isTrial() {
    return mode == RunMode.TRIAL;
  }

  /** A test and a trial leave no traces: they change no app and no memory. */
  public boolean isPractice() {
    return isTest() || isTrial();
  }

  public @Nullable TeamCase teamCase() {
    return parent == null ? null : parent.teamCase();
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
