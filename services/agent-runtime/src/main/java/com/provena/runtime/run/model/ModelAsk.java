package com.provena.runtime.run.model;

import org.jspecify.annotations.Nullable;

/** One question to the model. A fixed workflow gives its own prompt and offers no tools. */
public record ModelAsk(
    RunPlan plan, RunProgress progress, String stepKey, @Nullable String prompt) {}
