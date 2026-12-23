package com.provena.platform.security;

import com.provena.spec.RunMode;
import java.math.BigDecimal;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * The run that a sandboxed agent works for, and what is left of its budget. A team member also
 * names its master, because it may use only the tools that the master lends it.
 */
public record SandboxRun(
    UUID runId,
    UUID agentId,
    int version,
    RunMode mode,
    long tokensLeft,
    BigDecimal costLeft,
    String currency,
    @Nullable UUID parentAgentId,
    @Nullable Integer parentVersion) {}
