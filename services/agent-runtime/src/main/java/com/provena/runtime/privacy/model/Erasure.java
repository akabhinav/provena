package com.provena.runtime.privacy.model;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The wish to erase everything of one person, and how far it is. */
public record Erasure(
    UUID tenantId,
    UUID erasureId,
    String userId,
    String requestedBy,
    Instant requestedAt,
    int runs,
    @Nullable Instant finishedAt) {}
