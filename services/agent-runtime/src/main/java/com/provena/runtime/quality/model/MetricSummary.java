package com.provena.runtime.quality.model;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One metric over all measured runs, with the weakest run as the example. */
public record MetricSummary(
    String metric,
    double average,
    int runs,
    @Nullable Double minScore,
    UUID weakestRunId,
    double weakestScore,
    String reason) {}
