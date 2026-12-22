package com.provena.runtime.run.model;

import com.provena.contract.tool.ToolOutcome.ActionToApprove;
import com.provena.contract.tool.ToolOutcome;
import com.provena.platform.storage.ContentRef;
import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

/** The outcome of a tool call, saved as a message for the model. */
public record ToolStep(
    ToolOutcome.Status status,
    ContentRef message,
    @Nullable Object result,
    @Nullable String reason,
    boolean isOutsideText,
    ToolOutcome.@Nullable ActionToApprove action,
    long tokens,
    @Nullable BigDecimal cost) {

  public ToolStep {
    cost = cost == null ? BigDecimal.ZERO : cost;
  }

  public boolean needsPerson() {
    return status == ToolOutcome.Status.NEEDS_APPROVAL || status == ToolOutcome.Status.NEEDS_CHECK;
  }
}
