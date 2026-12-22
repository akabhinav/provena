package com.provena.platform.security;

import com.provena.spec.RunMode;
import java.util.UUID;

/** The run that a sandboxed agent works for, and what is left of its budget. */
public record SandboxRun(
    UUID runId, UUID agentId, int version, RunMode mode, long tokensLeft, String currency) {}
