package com.provena.runtime.review.model;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** What a person says about a run: good or not, and why. */
public record Opinion(boolean isGood, @Size(max = 1000) @Nullable String comment) {}
