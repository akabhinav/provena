package com.provena.runtime.privacy.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.Nullable;

/** How many days runs are kept. Nothing means that they stay. */
public record Keeping(@Nullable @Min(7) @Max(3650) Integer keepDays) {}
