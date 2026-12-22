package com.provena.contract.tool;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One action that an agent wants. The call ID stays the same in every retry. */
public record ToolCallRequest(
    @NotBlank String callId,
    @NotBlank String tool,
    @NotNull Map<String, Object> arguments,
    @NotNull RunContext run,
    boolean hasReadOutsideText,
    @Nullable UUID approvalId,
    @Nullable Rehearsal rehearsal) {

  /** Prepared answers for a test run. No business app is ever called. */
  public record Rehearsal(Map<String, Object> answers, boolean isApproved) {}
}
