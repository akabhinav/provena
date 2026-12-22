package com.provena.runtime.run.model;

import com.provena.platform.storage.ContentRef;
import java.math.BigDecimal;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** How a run ended. The answer is missing if the run did not finish. */
public record RunResult(
    UUID runId,
    RunStatus status,
    @Nullable ContentRef answer,
    @Nullable String reason,
    long tokens,
    BigDecimal cost) {}
