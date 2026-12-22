package com.provena.runtime.run.model;

import com.provena.contract.completion.StopReason;
import com.provena.contract.completion.ToolRequest;
import com.provena.contract.completion.Usage;
import com.provena.platform.storage.ContentRef;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * What the model said. The text is included only for a fixed workflow, whose later steps may use
 * it.
 *
 * <p>A problem means that the answer breaks a rule and needs one repair.
 */
public record ModelStep(
    ContentRef message,
    @Nullable ContentRef answer,
    @Nullable String text,
    List<ToolRequest> toolRequests,
    StopReason stop,
    @Nullable String problem,
    Usage usage,
    @Nullable Map<String, Object> fields) {

  public ModelStep {
    toolRequests = toolRequests == null ? List.of() : toolRequests;
  }
}
