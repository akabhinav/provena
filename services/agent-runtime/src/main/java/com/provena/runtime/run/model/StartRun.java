package com.provena.runtime.run.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A person or a system asks an agent to do something. The event's data is part of the request. */
public record StartRun(
    @NotNull UUID agentId,
    @NotBlank @Size(max = 200_000) String input,
    @Nullable UUID conversationId) {}
