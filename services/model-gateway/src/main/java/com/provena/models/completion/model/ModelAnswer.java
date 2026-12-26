package com.provena.models.completion.model;

import com.provena.contract.completion.StopReason;
import com.provena.contract.completion.ToolRequest;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** What the model said, before its cost is known. */
public record ModelAnswer(
    @Nullable String text,
    List<ToolRequest> toolRequests,
    StopReason stop,
    long inputTokens,
    long outputTokens) {

  public ModelAnswer withUsage(long input, long output) {
    return new ModelAnswer(text, toolRequests, stop, input, output);
  }
}
