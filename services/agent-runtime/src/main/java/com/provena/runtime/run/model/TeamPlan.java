package com.provena.runtime.run.model;

import org.jspecify.annotations.Nullable;

/** The member's run, or the reason why the work cannot be handed over. */
public record TeamPlan(@Nullable RunPlan plan, @Nullable String refusal) {}
