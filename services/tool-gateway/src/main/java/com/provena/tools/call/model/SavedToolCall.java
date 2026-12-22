package com.provena.tools.call.model;

import com.provena.contract.tool.ToolOutcome;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** A write that we already know about. */
public record SavedToolCall(
    String fingerprint, Status status, @Nullable ToolOutcome outcome, Instant sentAt) {

  /** How far the call has come. SENDING means that it may have happened. */
  public enum Status {
    SENDING,
    FINISHED,
    CHECK
  }
}
