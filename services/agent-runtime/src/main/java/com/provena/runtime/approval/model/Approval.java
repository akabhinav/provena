package com.provena.runtime.approval.model;

import com.provena.contract.approval.ApprovalVerdict;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A card that asks a person to decide about one exact action. */
public record Approval(
    UUID approvalId,
    UUID runId,
    UUID agentId,
    int agentVersion,
    String agentName,
    String callId,
    Kind kind,
    String tool,
    Map<String, Object> arguments,
    Map<String, Object> records,
    String reason,
    String fingerprint,
    String approverRole,
    String requestedBy,
    boolean isDecided,
    @Nullable ApprovalVerdict verdict,
    @Nullable String comment,
    @Nullable Map<String, Object> editedArguments,
    @Nullable String decidedBy,
    Instant createdAt) {

  /** An APPROVAL asks "may this happen?". A CHECK asks "did this happen?". */
  public enum Kind {
    APPROVAL,
    CHECK
  }
}
