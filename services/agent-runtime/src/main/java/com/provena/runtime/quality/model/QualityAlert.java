package com.provena.runtime.quality.model;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A metric that fell below the limit that people set. */
public record QualityAlert(
    UUID alertId,
    UUID agentId,
    String agentName,
    String metric,
    double average,
    double alertBelow,
    Instant startedAt,
    @Nullable Instant endedAt) {}
