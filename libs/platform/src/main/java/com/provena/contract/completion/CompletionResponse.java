package com.provena.contract.completion;

import java.util.List;
import org.jspecify.annotations.Nullable;

/** A model's answer, with the model that gave it and the real cost. */
public record CompletionResponse(
    @Nullable String text,
    List<ToolRequest> toolRequests,
    StopReason stop,
    String model,
    Usage usage) {}
