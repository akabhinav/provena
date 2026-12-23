package com.provena.runtime.memory.model;

import com.provena.spec.Memory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** What a person teaches an agent. */
public record NewMemory(@NotNull Memory.Kind kind, @NotBlank @Size(max = 1000) String text) {}
