package com.provena.runtime.channel.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** What a builder enters to connect an agent to a channel. */
public record NewChannel(
    @NotNull UUID agentId,
    Channel.@NotNull Kind kind,
    @NotBlank String name,
    @Nullable String signingSecret,
    @Nullable String botToken,
    @Nullable List<String> allowedSenders,
    @Nullable @Min(1) @Max(100_000) Integer mostPerDay,
    @Nullable @Pattern(regexp = "\\d{6,20}") String account) {}
