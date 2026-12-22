package com.provena.runtime.run.model;

import com.provena.platform.storage.ContentRef;
import java.math.BigDecimal;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A step as it is saved. Its content lives in object storage. */
public record StepRow(
    UUID runId,
    String key,
    StepSummary.StepKind kind,
    String title,
    String status,
    @Nullable ContentRef input,
    @Nullable ContentRef output,
    long tokens,
    BigDecimal cost,
    long millis) {}
