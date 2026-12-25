package com.provena.studio.pipeline.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A key with which a build pipeline tests one agent. */
public record PipelineKey(
    UUID keyId,
    UUID agentId,
    String name,
    @JsonIgnore byte[] secretHash,
    String createdBy,
    Instant createdAt,
    @Nullable Instant lastUsed) {}
