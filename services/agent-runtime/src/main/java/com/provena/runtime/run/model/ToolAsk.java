package com.provena.runtime.run.model;

import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One tool call of a run. The call ID stays the same in every retry. */
public record ToolAsk(
    RunPlan plan,
    String callId,
    String requestId,
    String tool,
    Map<String, Object> arguments,
    boolean hasReadOutsideText,
    @Nullable UUID approvalId,
    boolean isRehearsedApproval) {

  public ToolAsk {
    arguments = arguments == null ? Map.of() : arguments;
  }

  public ToolAsk withApproval(UUID newApprovalId) {
    return new ToolAsk(
        plan,
        callId,
        requestId,
        tool,
        arguments,
        hasReadOutsideText,
        newApprovalId,
        isRehearsedApproval);
  }

  /** Changed values are a new action, so they get a new call ID and are checked from the start. */
  public ToolAsk withArguments(Map<String, Object> changed, int round) {
    return new ToolAsk(
        plan,
        callId + ":edit" + round,
        requestId,
        tool,
        changed,
        hasReadOutsideText,
        null,
        isRehearsedApproval);
  }

  public ToolAsk approvedInRehearsal() {
    return new ToolAsk(plan, callId, requestId, tool, arguments, hasReadOutsideText, null, true);
  }
}
