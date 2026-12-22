package com.provena.studio.marketplace.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** Offers a published version to other companies. */
public record SharePackage(
    @NotNull UUID agentId, int version, @NotBlank @Size(max = 500) String summary) {}
