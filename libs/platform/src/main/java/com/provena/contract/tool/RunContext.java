package com.provena.contract.tool;

import com.provena.spec.RunMode;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The run that asks for an action, as the runtime knows it. */
public record RunContext(
    UUID runId,
    UUID agentId,
    int version,
    RunMode mode,
    boolean isForUser,
    @Nullable UUID parentAgentId,
    @Nullable Integer parentVersion) {}
