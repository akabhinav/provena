package com.provena.contract.tool;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** What happened to an action, or why it did not happen. */
public record ToolOutcome(
    Status status,
    @Nullable Object result,
    @Nullable String reason,
    boolean isOutsideText,
    @Nullable ActionToApprove action) {

  /** The five ways an action can end. */
  public enum Status {
    @JsonProperty("finished")
    FINISHED,
    @JsonProperty("failed")
    FAILED,
    @JsonProperty("refused")
    REFUSED,
    @JsonProperty("needs_approval")
    NEEDS_APPROVAL,
    @JsonProperty("needs_check")
    NEEDS_CHECK
  }

  /**
   * The exact action a person must decide on. The fingerprint covers its values and its records.
   */
  public record ActionToApprove(
      String fingerprint, String approverRole, Map<String, Object> records) {}

  public static ToolOutcome finished(@Nullable Object result, boolean isOutsideText) {
    return new ToolOutcome(Status.FINISHED, result, null, isOutsideText, null);
  }

  public static ToolOutcome failed(String reason) {
    return new ToolOutcome(Status.FAILED, null, reason, true, null);
  }

  public static ToolOutcome refused(String reason) {
    return new ToolOutcome(Status.REFUSED, null, reason, false, null);
  }

  public static ToolOutcome needsApproval(String reason, ActionToApprove action) {
    return new ToolOutcome(Status.NEEDS_APPROVAL, null, reason, false, action);
  }

  public static ToolOutcome needsCheck(String reason, ActionToApprove action) {
    return new ToolOutcome(Status.NEEDS_CHECK, null, reason, false, action);
  }
}
