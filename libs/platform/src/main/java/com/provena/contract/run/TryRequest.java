package com.provena.contract.run;

import jakarta.validation.constraints.Negative;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** A builder says something to a draft. A draft has a number below zero, so it never goes live. */
public record TryRequest(
    @NotNull UUID agentId,
    @Negative int version,
    @NotBlank @Size(max = 200_000) String input,
    @NotNull UUID conversationId) {}
