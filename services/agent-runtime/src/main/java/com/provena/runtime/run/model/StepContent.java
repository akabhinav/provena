package com.provena.runtime.run.model;

import org.jspecify.annotations.Nullable;

/** Exactly what went into a step and what came out, for replay. */
public record StepContent(@Nullable String input, @Nullable String output) {}
