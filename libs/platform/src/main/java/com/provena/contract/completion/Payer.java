package com.provena.contract.completion;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Who pays for a call. Agent and run are missing when a person works in the studio. */
public record Payer(
    @Nullable UUID agentId,
    @Nullable Integer version,
    @Nullable UUID runId,
    @Nullable Long runTokensLeft) {}
