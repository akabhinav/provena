package com.provena.tools.connection.model;

import com.provena.spec.ToolRisk;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

/** What an admin may change about an imported tool. */
public record ToolChange(
    @NotNull ToolRisk risk,
    boolean returnsOutsideText,
    @Nullable String requiredRole,
    @Nullable String description) {}
