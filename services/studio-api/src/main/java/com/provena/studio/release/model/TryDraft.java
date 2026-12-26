package com.provena.studio.release.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** What a builder says to a draft. */
public record TryDraft(@NotBlank @Size(max = 200_000) String input, @NotNull UUID conversationId) {}
