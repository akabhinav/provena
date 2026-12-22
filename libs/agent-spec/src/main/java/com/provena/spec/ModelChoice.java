package com.provena.spec;

import org.jspecify.annotations.Nullable;

/** The model tier an agent uses, and the tier to use when the first is down. */
public record ModelChoice(ModelTier tier, @Nullable ModelTier fallback) {}
